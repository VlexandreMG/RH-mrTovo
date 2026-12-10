package com.mrtovo.backend.service;

import com.mrtovo.backend.dto.AffectationPaiementDto;
import com.mrtovo.backend.dto.AffectationPaiementRequest;
import com.mrtovo.backend.dto.PaiementDto;
import com.mrtovo.backend.dto.PaiementRequest;
import com.mrtovo.backend.entity.AffectationPaiement;
import com.mrtovo.backend.entity.Facture;
import com.mrtovo.backend.entity.Paiement;
import com.mrtovo.backend.entity.StatutBonReception;
import com.mrtovo.backend.entity.StatutReglementFacture;
import com.mrtovo.backend.entity.StatutValidationFacture;
import com.mrtovo.backend.exception.RegleMetierException;
import com.mrtovo.backend.exception.RessourceIntrouvableException;
import com.mrtovo.backend.repository.FactureRepository;
import com.mrtovo.backend.repository.PaiementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Paiements fournisseur : un paiement peut couvrir plusieurs factures (FA-04).
 * Interdits tant que la facture n'est pas validee et que ses produits ne sont pas tous arrives (FA-03, FA-11).
 */
@Service
@Transactional
public class PaiementService {

    private final PaiementRepository paiementRepository;
    private final FactureRepository factureRepository;
    private final IdentifiantService identifiantService;

    public PaiementService(PaiementRepository paiementRepository,
                           FactureRepository factureRepository,
                           IdentifiantService identifiantService) {
        this.paiementRepository = paiementRepository;
        this.factureRepository = factureRepository;
        this.identifiantService = identifiantService;
    }

    @Transactional(readOnly = true)
    public List<PaiementDto> lister() {
        return paiementRepository.findAllByOrderByDatePaiementDescIdDesc().stream()
                .map(this::versDto)
                .toList();
    }

    public PaiementDto enregistrer(PaiementRequest request, String auteur) {
        if (request == null) {
            throw new RegleMetierException("Le paiement est obligatoire.");
        }
        LocalDate date = request.datePaiement() == null ? LocalDate.now() : request.datePaiement();
        if (request.affectations() == null || request.affectations().isEmpty()) {
            throw new RegleMetierException("Le paiement doit être affecté à au moins une facture.");
        }

        // Regroupe les montants par facture (une même facture peut être saisie sur deux lignes).
        Map<Long, BigDecimal> montants = new LinkedHashMap<>();
        for (AffectationPaiementRequest affectation : request.affectations()) {
            if (affectation == null || affectation.factureId() == null) {
                throw new RegleMetierException("Chaque affectation doit référencer une facture.");
            }
            BigDecimal montant = affectation.montant() == null ? BigDecimal.ZERO : affectation.montant();
            if (montant.signum() <= 0) {
                throw new RegleMetierException("Chaque montant affecté doit être supérieur à zéro.");
            }
            montants.merge(affectation.factureId(), montant, BigDecimal::add);
        }

        Paiement paiement = new Paiement();
        String reference = texte(request.reference());
        if (reference == null) {
            reference = identifiantService.prochaineReferencePaiement();
        } else if (paiementRepository.existsByReferenceIgnoreCase(reference)) {
            throw new RegleMetierException("La référence de paiement « " + reference + " » existe déjà.");
        }
        paiement.setReference(reference);
        paiement.setDatePaiement(date);
        paiement.setModePaiement(texte(request.modePaiement()));
        paiement.setAuteur(auteur);

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> entree : montants.entrySet()) {
            Facture facture = factureRepository.findByIdForUpdate(entree.getKey())
                    .orElseThrow(() -> new RessourceIntrouvableException(
                            "Facture #" + entree.getKey() + " introuvable."));
            if (facture.getStatutValidation() != StatutValidationFacture.VALIDEE) {
                throw new RegleMetierException("La facture « " + facture.getNumeroFournisseur()
                        + " » n'est pas validée : son paiement est interdit (FA-03, FA-17).");
            }
            if (facture.getBonReception().getStatut() != StatutBonReception.VALIDEE) {
                throw new RegleMetierException("Tous les produits de la facture « "
                        + facture.getNumeroFournisseur() + " » ne sont pas reçus (bon de réception non validé).");
            }
            if (facture.getStatutReglement() == StatutReglementFacture.SOLDEE) {
                throw new RegleMetierException("La facture « " + facture.getNumeroFournisseur()
                        + " » est déjà soldée.");
            }
            BigDecimal montant = entree.getValue();
            BigDecimal du = facture.montantDu();
            if (montant.compareTo(du) > 0) {
                throw new RegleMetierException("Le montant affecté à la facture « "
                        + facture.getNumeroFournisseur() + " » (" + affichage(montant)
                        + ") dépasse le reste à payer (" + affichage(du) + ") (FA-11).");
            }

            AffectationPaiement affectation = new AffectationPaiement();
            affectation.setFacture(facture);
            affectation.setMontant(arrondi(montant));
            paiement.addAffectation(affectation);
            total = total.add(montant);

            facture.setMontantPaye(arrondi(facture.getMontantPaye().add(montant)));
            facture.recalculerReglement();
            factureRepository.save(facture);
        }

        paiement.setMontant(arrondi(total));
        paiement = paiementRepository.save(paiement);
        return versDto(paiement);
    }

    private PaiementDto versDto(Paiement paiement) {
        List<AffectationPaiementDto> affectations = paiement.getAffectations().stream()
                .map(affectation -> new AffectationPaiementDto(
                        affectation.getFacture().getId(),
                        affectation.getFacture().getNumeroFournisseur(),
                        affectation.getMontant()))
                .toList();
        return new PaiementDto(
                paiement.getId(),
                paiement.getReference(),
                paiement.getDatePaiement(),
                paiement.getMontant(),
                paiement.getModePaiement(),
                paiement.getAuteur(),
                paiement.getDateCreation(),
                affectations);
    }

    private static String texte(String valeur) {
        if (valeur == null) {
            return null;
        }
        String propre = valeur.trim();
        return propre.isEmpty() ? null : propre;
    }

    private static String affichage(BigDecimal valeur) {
        return valeur == null ? "0" : valeur.stripTrailingZeros().toPlainString();
    }

    private static BigDecimal arrondi(BigDecimal valeur) {
        return (valeur == null ? BigDecimal.ZERO : valeur).setScale(2, RoundingMode.HALF_UP);
    }
}
