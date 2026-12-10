package com.mrtovo.backend.service;

import com.mrtovo.backend.config.AchatProperties;
import com.mrtovo.backend.dto.AvoirDto;
import com.mrtovo.backend.dto.AvoirRequest;
import com.mrtovo.backend.dto.ExceptionFactureRequest;
import com.mrtovo.backend.dto.FactureDto;
import com.mrtovo.backend.dto.FactureRequest;
import com.mrtovo.backend.dto.LigneFactureDto;
import com.mrtovo.backend.dto.LigneFactureRequest;
import com.mrtovo.backend.entity.Avoir;
import com.mrtovo.backend.entity.BonReception;
import com.mrtovo.backend.entity.Facture;
import com.mrtovo.backend.entity.LigneBonReception;
import com.mrtovo.backend.entity.LigneFacture;
import com.mrtovo.backend.entity.Produit;
import com.mrtovo.backend.entity.StatutBonReception;
import com.mrtovo.backend.entity.StatutReglementFacture;
import com.mrtovo.backend.entity.StatutSurplus;
import com.mrtovo.backend.entity.StatutValidationFacture;
import com.mrtovo.backend.entity.TypeLigneFacture;
import com.mrtovo.backend.exception.RegleMetierException;
import com.mrtovo.backend.exception.RessourceIntrouvableException;
import com.mrtovo.backend.repository.AvoirRepository;
import com.mrtovo.backend.repository.BonReceptionRepository;
import com.mrtovo.backend.repository.FactureRepository;
import com.mrtovo.backend.repository.LigneFactureRepository;
import com.mrtovo.backend.repository.ProduitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Factures fournisseur : rapprochement BC / reception / facture, blocage, validation et avoirs.
 * Regles FA-01 a FA-20 (voir documentation du module achat).
 */
@Service
@Transactional
public class FactureService {

    private final FactureRepository factureRepository;
    private final BonReceptionRepository bonReceptionRepository;
    private final ProduitRepository produitRepository;
    private final LigneFactureRepository ligneFactureRepository;
    private final AvoirRepository avoirRepository;
    private final AchatProperties proprietes;

    public FactureService(FactureRepository factureRepository,
                          BonReceptionRepository bonReceptionRepository,
                          ProduitRepository produitRepository,
                          LigneFactureRepository ligneFactureRepository,
                          AvoirRepository avoirRepository,
                          AchatProperties proprietes) {
        this.factureRepository = factureRepository;
        this.bonReceptionRepository = bonReceptionRepository;
        this.produitRepository = produitRepository;
        this.ligneFactureRepository = ligneFactureRepository;
        this.avoirRepository = avoirRepository;
        this.proprietes = proprietes;
    }

    @Transactional(readOnly = true)
    public List<FactureDto> lister() {
        return factureRepository.findAllByOrderByDateFactureDescIdDesc().stream()
                .map(this::versDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public FactureDto detail(Long id) {
        return versDto(trouver(id));
    }

    public FactureDto creer(FactureRequest request, String auteur) {
        if (request == null) {
            throw new RegleMetierException("La facture est obligatoire.");
        }
        String numero = texte(request.numeroFournisseur());
        if (numero == null) {
            throw new RegleMetierException("Le numéro de facture fournisseur est obligatoire.");
        }
        LocalDate dateFacture = request.dateFacture() == null ? LocalDate.now() : request.dateFacture();
        if (request.bonReceptionId() == null) {
            throw new RegleMetierException("Le bon de réception est obligatoire.");
        }
        if (request.lignes() == null || request.lignes().isEmpty()) {
            throw new RegleMetierException("La facture doit contenir au moins une ligne.");
        }
        if (factureRepository.existsByNumeroFournisseurIgnoreCase(numero)) {
            throw new RegleMetierException(
                    "La facture fournisseur « " + numero + " » est déjà enregistrée (FA-10).");
        }

        BonReception bon = bonReceptionRepository.findById(request.bonReceptionId())
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Bon de réception #" + request.bonReceptionId() + " introuvable."));

        BigDecimal tauxTVA = request.tauxTVA() == null ? BigDecimal.ZERO : request.tauxTVA();
        if (tauxTVA.signum() < 0 || tauxTVA.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new RegleMetierException("Le taux de TVA doit être compris entre 0 et 100 %.");
        }

        Facture facture = new Facture();
        facture.setNumeroFournisseur(numero);
        facture.setDateFacture(dateFacture);
        facture.setBonReception(bon);
        facture.setFournisseur(bon.getFournisseur());
        facture.setReferenceBC(texte(request.referenceBC()) != null
                ? texte(request.referenceBC())
                : bon.getReferenceCommande());
        facture.setTauxTVA(tauxTVA);
        facture.setCreePar(auteur);
        facture.setStatutReglement(StatutReglementFacture.A_PAYER);

        Map<Long, LigneBonReception> lignesBon = new HashMap<>();
        for (LigneBonReception ligne : bon.getLignes()) {
            lignesBon.put(ligne.getProduit().getId(), ligne);
        }

        Set<String> cles = new HashSet<>();
        Set<String> blocages = new LinkedHashSet<>();
        if (bon.getStatut() != StatutBonReception.VALIDEE) {
            blocages.add("Le bon de réception n'est pas encore validé : les produits facturés ne sont pas tous arrivés (FA-03).");
        }

        BigDecimal totalHT = BigDecimal.ZERO;
        boolean ligneSurplus = false;
        int index = 0;

        for (LigneFactureRequest ligneRequest : request.lignes()) {
            index++;
            if (ligneRequest.produitId() == null) {
                throw new RegleMetierException("Ligne " + index + " : le produit est obligatoire.");
            }
            Produit produit = produitRepository.findById(ligneRequest.produitId())
                    .orElseThrow(() -> new RessourceIntrouvableException(
                            "Produit #" + ligneRequest.produitId() + " introuvable."));
            TypeLigneFacture type = typeLigne(ligneRequest.type());
            if (!cles.add(produit.getId() + ":" + type)) {
                throw new RegleMetierException("Le produit " + produit.getNom()
                        + " apparaît plusieurs fois avec le même type de ligne.");
            }

            BigDecimal quantite = positif(ligneRequest.quantite(), "quantité facturée");
            if (quantite.signum() == 0) {
                throw new RegleMetierException("La quantité facturée doit être supérieure à zéro ("
                        + produit.getNom() + ").");
            }

            LigneBonReception ligneBon = lignesBon.get(produit.getId());
            BigDecimal prixReference = null;
            BigDecimal quantiteAcceptee = BigDecimal.ZERO;
            if (ligneBon != null) {
                prixReference = type == TypeLigneFacture.NORMALE
                        ? ligneBon.getPrixUnitaire()
                        : ligneBon.getPrixSurplusUnitaire();
                quantiteAcceptee = nz(type == TypeLigneFacture.NORMALE
                        ? ligneBon.getQuantiteAcceptee()
                        : ligneBon.getSurplusAccepte());
            }

            BigDecimal prix = ligneRequest.prixUnitaire() != null
                    ? positif(ligneRequest.prixUnitaire(), "prix unitaire")
                    : (prixReference == null ? BigDecimal.ZERO : prixReference);
            if (prixReference == null && ligneRequest.prixUnitaire() == null) {
                blocages.add("Prix unitaire manquant pour " + produit.getNom() + ".");
            }

            if (ligneBon == null) {
                blocages.add("Le produit " + produit.getNom() + " n'appartient pas au bon de réception.");
            } else {
                if (type == TypeLigneFacture.SURPLUS) {
                    if (bon.getStatutSurplus() == StatutSurplus.REFUSE) {
                        blocages.add("Le surplus de " + produit.getNom()
                                + " a été refusé : il ne peut pas être facturé (FA-05, FA-08).");
                    } else if (bon.getStatutSurplus() != StatutSurplus.ACCEPTE) {
                        blocages.add("Le surplus de " + produit.getNom()
                                + " n'a pas encore été accepté : facture bloquée (FA-08).");
                    }
                }
                if (quantite.compareTo(quantiteAcceptee.add(toleranceQuantite(quantiteAcceptee))) > 0) {
                    blocages.add("Quantité facturée (" + affichage(quantite) + ") supérieure à la quantité "
                            + (type == TypeLigneFacture.NORMALE ? "reçue acceptée" : "de surplus accepté")
                            + " (" + affichage(quantiteAcceptee) + ") pour " + produit.getNom() + " (FA-07, FA-09).");
                }
                BigDecimal deja = nz(ligneFactureRepository.quantiteDejaFacturee(
                        bon.getId(), produit.getId(), type));
                if (deja.add(quantite).compareTo(quantiteAcceptee.add(toleranceQuantite(quantiteAcceptee))) > 0) {
                    blocages.add("La quantité déjà facturée pour " + produit.getNom()
                            + " dépasserait la quantité reçue acceptée (FA-18).");
                }
                if (prixReference != null
                        && prix.subtract(prixReference).abs().compareTo(tolerancePrix(prixReference)) > 0) {
                    blocages.add("Écart de prix sur " + produit.getNom() + " : facturé " + affichage(prix)
                            + " / commandé " + affichage(prixReference) + " (FA-07, FA-16).");
                }
            }

            if (type == TypeLigneFacture.SURPLUS) {
                ligneSurplus = true;
            }

            LigneFacture ligne = new LigneFacture();
            ligne.setProduit(produit);
            ligne.setType(type);
            ligne.setQuantite(quantite);
            ligne.setPrixUnitaire(prix);
            ligne.setMontantHT(arrondi(quantite.multiply(prix)));
            ligne.setLigneBonReception(ligneBon);
            ligne.setDateEcheance(dateFacture.plusDays(type == TypeLigneFacture.SURPLUS
                    ? delaiSurplus(bon)
                    : delaiNormal(bon)));
            facture.addLigne(ligne);
            totalHT = totalHT.add(ligne.getMontantHT());
        }

        BigDecimal ht = arrondi(totalHT);
        BigDecimal tva = arrondi(ht.multiply(tauxTVA).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
        facture.setMontantHT(ht);
        facture.setMontantTVA(tva);
        facture.setMontantTTC(arrondi(ht.add(tva)));
        facture.setDateEcheanceNormale(dateFacture.plusDays(delaiNormal(bon)));
        facture.setDateEcheanceSurplus(ligneSurplus ? dateFacture.plusDays(delaiSurplus(bon)) : null);

        if (blocages.isEmpty()) {
            facture.setStatutValidation(StatutValidationFacture.A_CONTROLER);
            facture.setMotifBlocage(null);
        } else {
            facture.setStatutValidation(StatutValidationFacture.BLOQUEE);
            facture.setMotifBlocage(String.join(" ", blocages));
        }

        facture = factureRepository.save(facture);
        return versDto(facture);
    }

    /** Rejoue le rapprochement sur une facture existante. */
    public FactureDto controler(Long id) {
        Facture facture = factureRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Facture #" + id + " introuvable."));
        Set<String> blocages = blocages(facture);
        if (blocages.isEmpty()) {
            if (facture.getStatutValidation() == StatutValidationFacture.BLOQUEE) {
                facture.setStatutValidation(StatutValidationFacture.A_CONTROLER);
            }
            facture.setMotifBlocage(null);
        } else {
            facture.setStatutValidation(StatutValidationFacture.BLOQUEE);
            facture.setMotifBlocage(String.join(" ", blocages));
        }
        facture = factureRepository.save(facture);
        return versDto(facture);
    }

    /** Validation par la finance : autorise le paiement (FA-17, FA-20). */
    public FactureDto valider(Long id, String auteur) {
        Facture facture = factureRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Facture #" + id + " introuvable."));
        if (facture.getStatutValidation() == StatutValidationFacture.BLOQUEE) {
            throw new RegleMetierException(
                    "La facture est bloquée : corrigez l'écart ou autorisez une exception motivée.");
        }
        facture.setStatutValidation(StatutValidationFacture.VALIDEE);
        facture.setMotifBlocage(null);
        facture = factureRepository.save(facture);
        return versDto(facture);
    }

    /** Exception motivée de la finance pour débloquer une facture (FA-17). */
    public FactureDto exception(Long id, ExceptionFactureRequest request, String auteur) {
        Facture facture = factureRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Facture #" + id + " introuvable."));
        if (facture.getStatutValidation() != StatutValidationFacture.BLOQUEE) {
            throw new RegleMetierException("Seule une facture bloquée peut faire l'objet d'une exception.");
        }
        String motif = texte(request == null ? null : request.motif());
        if (motif == null) {
            throw new RegleMetierException("Le motif de l'exception est obligatoire.");
        }
        facture.setStatutValidation(StatutValidationFacture.VALIDEE);
        facture.setMotifBlocage("Exception autorisée : " + motif);
        facture = factureRepository.save(facture);
        return versDto(facture);
    }

    /** Avoir fournisseur : deduction du montant du (FA-13). */
    public FactureDto avoir(Long id, AvoirRequest request, String auteur) {
        Facture facture = factureRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Facture #" + id + " introuvable."));
        BigDecimal montant = positif(request == null ? null : request.montant(), "montant de l'avoir");
        if (montant.signum() == 0) {
            throw new RegleMetierException("Le montant de l'avoir doit être supérieur à zéro.");
        }
        BigDecimal dejaReduit = nz(facture.getMontantPaye()).add(nz(facture.getMontantAvoir()));
        BigDecimal disponible = facture.getMontantTTC().subtract(dejaReduit).max(BigDecimal.ZERO);
        if (montant.compareTo(disponible) > 0) {
            throw new RegleMetierException("L'avoir (" + affichage(montant)
                    + ") dépasse le montant encore dû (" + affichage(disponible) + ").");
        }

        Avoir avoir = new Avoir();
        avoir.setNumero(texte(request.numero()));
        avoir.setDateAvoir(request.dateAvoir() == null ? LocalDate.now() : request.dateAvoir());
        avoir.setMontant(arrondi(montant));
        avoir.setMotif(texte(request.motif()));
        avoir.setAuteur(auteur);
        avoir.setFacture(facture);
        facture.getAvoirs().add(avoir);

        facture.setMontantAvoir(arrondi(nz(facture.getMontantAvoir()).add(montant)));
        facture.recalculerReglement();
        facture = factureRepository.save(facture);
        return versDto(facture);
    }

    // ------------------------------------------------------------------
    // Rapprochement (FA-07, FA-09, FA-15, FA-18)
    // ------------------------------------------------------------------

    private Set<String> blocages(Facture facture) {
        Set<String> raisons = new LinkedHashSet<>();
        BonReception bon = facture.getBonReception();
        if (bon.getStatut() != StatutBonReception.VALIDEE) {
            raisons.add("Le bon de réception n'est pas validé (FA-03).");
        }
        Map<Long, LigneBonReception> lignesBon = new HashMap<>();
        for (LigneBonReception ligne : bon.getLignes()) {
            lignesBon.put(ligne.getProduit().getId(), ligne);
        }
        for (LigneFacture ligne : facture.getLignes()) {
            LigneBonReception ligneBon = lignesBon.get(ligne.getProduit().getId());
            if (ligneBon == null) {
                raisons.add("Le produit " + ligne.getProduit().getNom() + " n'appartient pas au bon de réception.");
                continue;
            }
            if (ligne.getType() == TypeLigneFacture.SURPLUS) {
                if (bon.getStatutSurplus() == StatutSurplus.REFUSE) {
                    raisons.add("Le surplus de " + ligne.getProduit().getNom() + " a été refusé (FA-05, FA-08).");
                } else if (bon.getStatutSurplus() != StatutSurplus.ACCEPTE) {
                    raisons.add("Le surplus de " + ligne.getProduit().getNom() + " n'est pas accepté (FA-08).");
                }
            }
            BigDecimal acceptee = nz(ligne.getType() == TypeLigneFacture.NORMALE
                    ? ligneBon.getQuantiteAcceptee()
                    : ligneBon.getSurplusAccepte());
            BigDecimal deja = nz(ligneFactureRepository.quantiteDejaFacturee(
                    bon.getId(), ligne.getProduit().getId(), ligne.getType()));
            if (deja.compareTo(acceptee.add(toleranceQuantite(acceptee))) > 0) {
                raisons.add("Quantité facturée supérieure à la quantité reçue acceptée pour "
                        + ligne.getProduit().getNom() + " (FA-07, FA-09, FA-18).");
            }
            BigDecimal reference = ligne.getType() == TypeLigneFacture.NORMALE
                    ? ligneBon.getPrixUnitaire()
                    : ligneBon.getPrixSurplusUnitaire();
            if (reference != null
                    && nz(ligne.getPrixUnitaire()).subtract(reference).abs()
                    .compareTo(tolerancePrix(reference)) > 0) {
                raisons.add("Écart de prix sur " + ligne.getProduit().getNom() + " (FA-07, FA-16).");
            }
        }
        return raisons;
    }

    // ------------------------------------------------------------------
    // Outils
    // ------------------------------------------------------------------

    private BigDecimal tolerancePrix(BigDecimal reference) {
        BigDecimal pourcentage = proprietes.getTolerancePrixPourcent() == null
                ? BigDecimal.ZERO : proprietes.getTolerancePrixPourcent();
        return reference.abs().multiply(pourcentage)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal toleranceQuantite(BigDecimal reference) {
        BigDecimal pourcentage = proprietes.getToleranceQuantitePourcent() == null
                ? BigDecimal.ZERO : proprietes.getToleranceQuantitePourcent();
        return reference.abs().multiply(pourcentage)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private int delaiNormal(BonReception bon) {
        return bon.getDelaiPaiementJours() == null ? 0 : bon.getDelaiPaiementJours();
    }

    private int delaiSurplus(BonReception bon) {
        return bon.getDelaiPaiementSurplusJours() == null ? delaiNormal(bon) : bon.getDelaiPaiementSurplusJours();
    }

    private TypeLigneFacture typeLigne(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return TypeLigneFacture.NORMALE;
        }
        try {
            return TypeLigneFacture.valueOf(valeur.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new RegleMetierException("Type de ligne inconnu : " + valeur);
        }
    }

    private Facture trouver(Long id) {
        return factureRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Facture #" + id + " introuvable."));
    }

    private FactureDto versDto(Facture facture) {
        List<LigneFactureDto> lignes = facture.getLignes().stream()
                .map(ligne -> new LigneFactureDto(
                        ligne.getId(),
                        ligne.getProduit().getId(),
                        ligne.getProduit().getNom(),
                        ligne.getType().name(),
                        ligne.getQuantite(),
                        ligne.getPrixUnitaire(),
                        ligne.getMontantHT(),
                        ligne.getDateEcheance()))
                .toList();

        List<AvoirDto> avoirs = facture.getAvoirs().stream()
                .map(avoir -> new AvoirDto(
                        avoir.getId(),
                        avoir.getNumero(),
                        avoir.getDateAvoir(),
                        avoir.getMontant(),
                        avoir.getMotif(),
                        avoir.getAuteur(),
                        avoir.getDateCreation()))
                .toList();

        return new FactureDto(
                facture.getId(),
                facture.getNumeroFournisseur(),
                facture.getDateFacture(),
                facture.getBonReception().getId(),
                facture.getBonReception().getNumero(),
                facture.getFournisseur().getId(),
                nomFournisseur(facture),
                facture.getReferenceBC(),
                facture.getTauxTVA(),
                facture.getMontantHT(),
                facture.getMontantTVA(),
                facture.getMontantTTC(),
                facture.getMontantPaye(),
                facture.getMontantAvoir(),
                arrondi(facture.montantDu()),
                facture.getStatutValidation().name(),
                facture.getStatutReglement().name(),
                facture.getDateEcheanceNormale(),
                facture.getDateEcheanceSurplus(),
                facture.getMotifBlocage(),
                facture.getCreePar(),
                facture.getDateCreation(),
                lignes,
                avoirs);
    }

    private String nomFournisseur(Facture facture) {
        return (facture.getFournisseur().getNom() + " "
                + (facture.getFournisseur().getPrenom() == null ? "" : facture.getFournisseur().getPrenom())).trim();
    }

    private static BigDecimal positif(BigDecimal valeur, String libelle) {
        BigDecimal propre = valeur == null ? BigDecimal.ZERO : valeur;
        if (propre.signum() < 0) {
            throw new RegleMetierException("La " + libelle + " ne peut pas être négative.");
        }
        return propre;
    }

    private static String texte(String valeur) {
        if (valeur == null) {
            return null;
        }
        String propre = valeur.trim();
        return propre.isEmpty() ? null : propre;
    }

    private static String affichage(BigDecimal valeur) {
        return nz(valeur).stripTrailingZeros().toPlainString();
    }

    private static BigDecimal nz(BigDecimal valeur) {
        return valeur == null ? BigDecimal.ZERO : valeur;
    }

    private static BigDecimal arrondi(BigDecimal valeur) {
        return nz(valeur).setScale(2, RoundingMode.HALF_UP);
    }
}
