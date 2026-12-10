package com.mrtovo.backend.service;

import com.mrtovo.backend.dto.BonReceptionDto;
import com.mrtovo.backend.dto.BonReceptionRequest;
import com.mrtovo.backend.dto.DecisionSurplusRequest;
import com.mrtovo.backend.dto.LigneBonReceptionDto;
import com.mrtovo.backend.dto.LigneBonReceptionRequest;
import com.mrtovo.backend.entity.BonReception;
import com.mrtovo.backend.entity.DemandeAchat;
import com.mrtovo.backend.entity.Facture;
import com.mrtovo.backend.entity.Fournisseur;
import com.mrtovo.backend.entity.LigneBonReception;
import com.mrtovo.backend.entity.Produit;
import com.mrtovo.backend.entity.StatutBonReception;
import com.mrtovo.backend.entity.StatutSurplus;
import com.mrtovo.backend.entity.Stock;
import com.mrtovo.backend.entity.TypeLigneFacture;
import com.mrtovo.backend.exception.RegleMetierException;
import com.mrtovo.backend.exception.RessourceIntrouvableException;
import com.mrtovo.backend.repository.BonReceptionRepository;
import com.mrtovo.backend.repository.DemandeAchatRepository;
import com.mrtovo.backend.repository.FactureRepository;
import com.mrtovo.backend.repository.FournisseurRepository;
import com.mrtovo.backend.repository.LigneFactureRepository;
import com.mrtovo.backend.repository.ProduitRepository;
import com.mrtovo.backend.repository.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Bons de reception fournisseur (Bloc achat) : saisie des quantites recues / acceptees / refusees,
 * decision sur le surplus et entree en stock a la validation.
 */
@Service
@Transactional
public class BonReceptionService {

    private final BonReceptionRepository bonReceptionRepository;
    private final ProduitRepository produitRepository;
    private final FournisseurRepository fournisseurRepository;
    private final DemandeAchatRepository demandeAchatRepository;
    private final StockRepository stockRepository;
    private final FactureRepository factureRepository;
    private final LigneFactureRepository ligneFactureRepository;
    private final IdentifiantService identifiantService;

    public BonReceptionService(BonReceptionRepository bonReceptionRepository,
                               ProduitRepository produitRepository,
                               FournisseurRepository fournisseurRepository,
                               DemandeAchatRepository demandeAchatRepository,
                               StockRepository stockRepository,
                               FactureRepository factureRepository,
                               LigneFactureRepository ligneFactureRepository,
                               IdentifiantService identifiantService) {
        this.bonReceptionRepository = bonReceptionRepository;
        this.produitRepository = produitRepository;
        this.fournisseurRepository = fournisseurRepository;
        this.demandeAchatRepository = demandeAchatRepository;
        this.stockRepository = stockRepository;
        this.factureRepository = factureRepository;
        this.ligneFactureRepository = ligneFactureRepository;
        this.identifiantService = identifiantService;
    }

    @Transactional(readOnly = true)
    public List<BonReceptionDto> lister() {
        return bonReceptionRepository.findAllByOrderByDateReceptionDescIdDesc().stream()
                .map(this::versDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public BonReceptionDto detail(Long id) {
        return versDto(trouver(id));
    }

    public BonReceptionDto creer(BonReceptionRequest request, String auteur) {
        if (request == null) {
            throw new RegleMetierException("Le bon de réception est obligatoire.");
        }
        if (request.fournisseurId() == null) {
            throw new RegleMetierException("Le fournisseur est obligatoire.");
        }
        if (request.lignes() == null || request.lignes().isEmpty()) {
            throw new RegleMetierException("Le bon de réception doit contenir au moins une ligne.");
        }

        Fournisseur fournisseur = fournisseurRepository.findById(request.fournisseurId())
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Fournisseur #" + request.fournisseurId() + " introuvable."));

        String numero = texte(request.numero());
        if (numero == null) {
            numero = identifiantService.prochainNumeroBonReception();
        }
        if (bonReceptionRepository.existsByNumeroIgnoreCase(numero)) {
            throw new RegleMetierException("Le bon de réception « " + numero + " » existe déjà.");
        }

        BonReception bon = new BonReception();
        bon.setNumero(numero);
        bon.setDateReception(request.dateReception() == null ? LocalDate.now() : request.dateReception());
        bon.setFournisseur(fournisseur);
        bon.setReferenceCommande(texte(request.referenceCommande()));
        bon.setDelaiPaiementJours(delai(request.delaiPaiementJours(), 0, "délai de paiement"));
        if (request.demandeAchatId() != null) {
            DemandeAchat demande = demandeAchatRepository.findById(request.demandeAchatId())
                    .orElseThrow(() -> new RessourceIntrouvableException(
                            "Demande d'achat #" + request.demandeAchatId() + " introuvable."));
            bon.setDemandeAchat(demande);
        }
        bon.setCreePar(auteur);

        Set<Long> produits = new HashSet<>();
        for (LigneBonReceptionRequest ligneRequest : request.lignes()) {
            if (ligneRequest.produitId() == null) {
                throw new RegleMetierException("Chaque ligne doit référencer un produit.");
            }
            if (!produits.add(ligneRequest.produitId())) {
                throw new RegleMetierException("Un produit ne peut apparaître qu'une seule fois dans le bon de réception.");
            }
            Produit produit = produitRepository.findById(ligneRequest.produitId())
                    .orElseThrow(() -> new RessourceIntrouvableException(
                            "Produit #" + ligneRequest.produitId() + " introuvable."));

            BigDecimal commandee = positifOuZero(ligneRequest.quantiteCommandee(), "quantité commandée");
            BigDecimal recue = positifOuZero(ligneRequest.quantiteRecue(), "quantité reçue");
            BigDecimal acceptee = ligneRequest.quantiteAcceptee() == null
                    ? recue.min(commandee)
                    : positifOuZero(ligneRequest.quantiteAcceptee(), "quantité acceptée");

            if (acceptee.compareTo(recue) > 0) {
                throw new RegleMetierException("La quantité acceptée ne peut pas dépasser la quantité reçue ("
                        + produit.getNom() + ").");
            }
            if (acceptee.compareTo(commandee) > 0) {
                throw new RegleMetierException("La quantité acceptée ne peut pas dépasser la quantité commandée ("
                        + produit.getNom() + ") : le dépassement est un surplus.");
            }

            BigDecimal surplusRecu = recue.subtract(commandee).max(BigDecimal.ZERO);
            BigDecimal refusee = recue.subtract(acceptee).subtract(surplusRecu).max(BigDecimal.ZERO);
            BigDecimal prix = positifOuZero(ligneRequest.prixUnitaire(), "prix unitaire");
            BigDecimal prixSurplus = ligneRequest.prixSurplusUnitaire() == null
                    ? null
                    : positifOuZero(ligneRequest.prixSurplusUnitaire(), "prix du surplus");

            LigneBonReception ligne = new LigneBonReception();
            ligne.setProduit(produit);
            ligne.setQuantiteCommandee(commandee);
            ligne.setQuantiteRecue(recue);
            ligne.setQuantiteAcceptee(acceptee);
            ligne.setQuantiteRefusee(refusee);
            ligne.setSurplusRecu(surplusRecu);
            ligne.setSurplusAccepte(BigDecimal.ZERO);
            ligne.setPrixUnitaire(prix);
            ligne.setPrixSurplusUnitaire(prixSurplus);
            bon.addLigne(ligne);
        }

        if (bon.aUnSurplus()) {
            bon.setStatutSurplus(StatutSurplus.EN_ATTENTE);
            bon.setDelaiPaiementSurplusJours(delai(request.delaiPaiementSurplusJours(),
                    bon.getDelaiPaiementJours(), "délai de paiement du surplus"));
        } else {
            bon.setStatutSurplus(StatutSurplus.NON_CONCERNE);
            bon.setDelaiPaiementSurplusJours(null);
        }

        bon = bonReceptionRepository.save(bon);
        return versDto(bon);
    }

    /** La direction accepte ou refuse le surplus d'une reception (FA-05, FA-06, FA-08). */
    public BonReceptionDto deciderSurplus(Long id, DecisionSurplusRequest request, String auteur) {
        BonReception bon = bonReceptionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Bon de réception #" + id + " introuvable."));

        if (bon.getStatut() == StatutBonReception.VALIDEE) {
            throw new RegleMetierException("Le bon de réception est déjà validé : sa décision de surplus est figée.");
        }
        if (!bon.aUnSurplus()) {
            throw new RegleMetierException("Ce bon de réception ne contient aucun surplus.");
        }
        if (bon.getStatutSurplus() != StatutSurplus.EN_ATTENTE) {
            throw new RegleMetierException("La décision sur le surplus a déjà été prise.");
        }
        if (request == null || request.accepte() == null) {
            throw new RegleMetierException("Indiquez si le surplus est accepté ou refusé.");
        }

        boolean accepte = request.accepte();
        for (LigneBonReception ligne : bon.getLignes()) {
            ligne.setSurplusAccepte(accepte ? nz(ligne.getSurplusRecu()) : BigDecimal.ZERO);
        }
        bon.setStatutSurplus(accepte ? StatutSurplus.ACCEPTE : StatutSurplus.REFUSE);
        bon.setMotifSurplus(texte(request.motif()));
        bon.setSurplusDecidePar(auteur);
        bon.setSurplusDecideLe(OffsetDateTime.now());
        bon = bonReceptionRepository.save(bon);
        return versDto(bon);
    }

    /** Valide la reception : les quantites acceptees (et le surplus accepte) entrent en stock. */
    public BonReceptionDto valider(Long id, String auteur) {
        BonReception bon = bonReceptionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Bon de réception #" + id + " introuvable."));

        if (bon.getStatut() == StatutBonReception.VALIDEE) {
            return versDto(bon);
        }
        if (bon.getLignes().isEmpty()) {
            throw new RegleMetierException("Le bon de réception ne contient aucune ligne.");
        }
        if (bon.aUnSurplus() && bon.getStatutSurplus() == StatutSurplus.EN_ATTENTE) {
            throw new RegleMetierException(
                    "Décidez d'abord du surplus (accepté ou refusé) avant de valider la réception.");
        }

        if (!bon.isStockApplique()) {
            for (LigneBonReception ligne : bon.getLignes()) {
                BigDecimal entree = nz(ligne.getQuantiteAcceptee()).add(nz(ligne.getSurplusAccepte()));
                ajouterAuStock(ligne.getProduit(), entree);
            }
            bon.setStockApplique(true);
        }
        bon.setStatut(StatutBonReception.VALIDEE);
        bon = bonReceptionRepository.save(bon);
        return versDto(bon);
    }

    // ------------------------------------------------------------------
    // Sortie DTO
    // ------------------------------------------------------------------

    private BonReceptionDto versDto(BonReception bon) {
        BigDecimal montantFacture = BigDecimal.ZERO;
        BigDecimal montantPaye = BigDecimal.ZERO;
        BigDecimal montantAvoir = BigDecimal.ZERO;
        for (Facture facture : factureRepository.findByBonReceptionIdOrderByIdAsc(bon.getId())) {
            montantFacture = montantFacture.add(nz(facture.getMontantTTC()));
            montantPaye = montantPaye.add(nz(facture.getMontantPaye()));
            montantAvoir = montantAvoir.add(nz(facture.getMontantAvoir()));
        }
        BigDecimal reste = montantFacture.subtract(montantPaye).subtract(montantAvoir).max(BigDecimal.ZERO);

        List<LigneBonReceptionDto> lignes = bon.getLignes().stream()
                .map(ligne -> new LigneBonReceptionDto(
                        ligne.getId(),
                        ligne.getProduit().getId(),
                        ligne.getProduit().getNom(),
                        ligne.getQuantiteCommandee(),
                        ligne.getQuantiteRecue(),
                        ligne.getQuantiteAcceptee(),
                        ligne.getQuantiteRefusee(),
                        ligne.getSurplusRecu(),
                        ligne.getSurplusAccepte(),
                        ligne.getPrixUnitaire(),
                        ligne.getPrixSurplusUnitaire(),
                        arrondi(ligne.montantAccepteHT()),
                        arrondi(ligne.montantSurplusHT()),
                        nz(ligneFactureRepository.quantiteDejaFacturee(
                                bon.getId(), ligne.getProduit().getId(), TypeLigneFacture.NORMALE)),
                        nz(ligneFactureRepository.quantiteDejaFacturee(
                                bon.getId(), ligne.getProduit().getId(), TypeLigneFacture.SURPLUS))))
                .toList();

        return new BonReceptionDto(
                bon.getId(),
                bon.getNumero(),
                bon.getDateReception(),
                bon.getFournisseur().getId(),
                nomFournisseur(bon.getFournisseur()),
                bon.getDemandeAchat() == null ? null : bon.getDemandeAchat().getId(),
                bon.getReferenceCommande(),
                bon.getStatut().name(),
                bon.getStatutSurplus().name(),
                bon.getDelaiPaiementJours(),
                bon.getDelaiPaiementSurplusJours(),
                bon.getMotifSurplus(),
                bon.getSurplusDecidePar(),
                bon.getSurplusDecideLe(),
                bon.isStockApplique(),
                bon.getCreePar(),
                bon.getDateCreation(),
                arrondi(bon.totalAccepteHT()),
                arrondi(bon.totalSurplusHT()),
                arrondi(montantFacture),
                arrondi(montantPaye),
                arrondi(reste),
                lignes);
    }

    private String nomFournisseur(Fournisseur fournisseur) {
        return (fournisseur.getNom() + " " + (fournisseur.getPrenom() == null ? "" : fournisseur.getPrenom())).trim();
    }

    private BonReception trouver(Long id) {
        return bonReceptionRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Bon de réception #" + id + " introuvable."));
    }

    private void ajouterAuStock(Produit produit, BigDecimal quantite) {
        if (quantite == null || quantite.signum() <= 0) {
            return;
        }
        int entier;
        try {
            entier = quantite.setScale(0, RoundingMode.UNNECESSARY).intValueExact();
        } catch (ArithmeticException exception) {
            throw new RegleMetierException(
                    "Le stock est suivi en unités entières : la quantité reçue pour " + produit.getNom()
                            + " doit être entière.");
        }
        Stock stock = stockRepository.findStockByProduitIdForUpdate(produit.getId()).orElse(null);
        if (stock == null) {
            stock = new Stock(produit, entier);
        } else {
            stock.setQuantite((stock.getQuantite() == null ? 0 : stock.getQuantite()) + entier);
        }
        stockRepository.save(stock);
    }

    private static BigDecimal positifOuZero(BigDecimal valeur, String libelle) {
        BigDecimal propre = valeur == null ? BigDecimal.ZERO : valeur;
        if (propre.signum() < 0) {
            throw new RegleMetierException("La " + libelle + " ne peut pas être négative.");
        }
        return propre;
    }

    private static int delai(Integer valeur, int defaut, String libelle) {
        int propre = valeur == null ? defaut : valeur;
        if (propre < 0) {
            throw new RegleMetierException("Le " + libelle + " ne peut pas être négatif.");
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

    private static BigDecimal nz(BigDecimal valeur) {
        return valeur == null ? BigDecimal.ZERO : valeur;
    }

    private static BigDecimal arrondi(BigDecimal valeur) {
        return nz(valeur).setScale(2, RoundingMode.HALF_UP);
    }
}
