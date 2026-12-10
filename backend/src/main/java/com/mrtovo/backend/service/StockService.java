package com.mrtovo.backend.service;

import com.mrtovo.backend.entity.BonDeLivraison;
import com.mrtovo.backend.entity.BonDeLivraisonDetail;
import com.mrtovo.backend.entity.DemandeAchat;
import com.mrtovo.backend.entity.StatutDemandeAchat;
import com.mrtovo.backend.entity.Stock;
import com.mrtovo.backend.exception.RegleMetierException;
import com.mrtovo.backend.exception.RessourceIntrouvableException;
import com.mrtovo.backend.repository.BonDeLivraisonDetailRepository;
import com.mrtovo.backend.repository.BonDeLivraisonRepository;
import com.mrtovo.backend.repository.DemandeAchatRepository;
import com.mrtovo.backend.repository.StatutDemandeAchatRepository;
import com.mrtovo.backend.repository.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class StockService {

    private static final long STATUT_EN_ATTENTE_FOURNISSEUR = 2L;
    private static final long STATUT_DANS_LE_STOCK = 3L;
    private static final long STATUT_EN_ATTENTE_VALIDATION = 1L;
    private static final long STATUT_REJETEE = 5L;

    private final StockRepository stockRepository;
    private final DemandeAchatRepository demandeAchatRepository;
    private final StatutDemandeAchatRepository statutDemandeAchatRepository;
    private final BonDeLivraisonRepository bonDeLivraisonRepository;
    private final BonDeLivraisonDetailRepository bonDeLivraisonDetailRepository;

    public StockService(
            StockRepository stockRepository,
            DemandeAchatRepository demandeAchatRepository,
            StatutDemandeAchatRepository statutDemandeAchatRepository,
            BonDeLivraisonRepository bonDeLivraisonRepository,
            BonDeLivraisonDetailRepository bonDeLivraisonDetailRepository) {
        this.stockRepository = stockRepository;
        this.demandeAchatRepository = demandeAchatRepository;
        this.statutDemandeAchatRepository = statutDemandeAchatRepository;
        this.bonDeLivraisonRepository = bonDeLivraisonRepository;
        this.bonDeLivraisonDetailRepository = bonDeLivraisonDetailRepository;
    }

    @Transactional(readOnly = true)
    public List<Stock> getAllStocks() {
        return stockRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Stock getStockByProduitId(Long produitId) {
        return stockRepository.findStockByProduitId(produitId)
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Aucun stock trouvé pour le produit #" + produitId));
    }

    public void checkStockForProduct(Long demandeAchatId) {
        DemandeAchat demande = demandeAchatRepository.findByIdForUpdate(demandeAchatId)
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Demande d'achat #" + demandeAchatId + " introuvable"));

        if (demande.getStatutDemandeAchat() == null
                || !Long.valueOf(STATUT_EN_ATTENTE_FOURNISSEUR)
                .equals(demande.getStatutDemandeAchat().getId())) {
            throw new RegleMetierException(
                    "La demande doit être au statut « En attente fournisseur » pour vérifier le stock.");
        }

        BigDecimal quantiteDemandee = demande.getQuantite();
        if (quantiteDemandee == null || quantiteDemandee.signum() <= 0) {
            throw new RegleMetierException("La quantité demandée doit être supérieure à zéro.");
        }

        int quantiteDemandeeEntiere = toStockQuantity(quantiteDemandee);
        Optional<Stock> stockOptionnel = stockRepository.findStockByProduitIdForUpdate(demande.getProduit().getId());
        Stock stock = stockOptionnel.orElse(null);
        if (stock != null && stock.getQuantite() == null) {
            throw new RegleMetierException("La quantité enregistrée en stock est invalide.");
        }
        int quantiteDisponible = stock == null ? 0 : stock.getQuantite();

        if (quantiteDisponible < 0) {
            throw new RegleMetierException("La quantité en stock ne peut pas être négative.");
        }

        if (quantiteDisponible >= quantiteDemandeeEntiere) {
            stock.setQuantite(quantiteDisponible - quantiteDemandeeEntiere);
            stockRepository.save(stock);
            demande.setStatutDemandeAchat(getStatut(STATUT_DANS_LE_STOCK));
            demandeAchatRepository.save(demande);
            return;
        }

        int quantiteManquante = quantiteDemandeeEntiere - quantiteDisponible;
        if (stock != null) {
            stock.setQuantite(0);
            stockRepository.save(stock);
        }

        DemandeAchat nouvelleDemande = creerDemandePourReliquat(demande, quantiteManquante);
        demandeAchatRepository.save(nouvelleDemande);

        demande.setStatutDemandeAchat(getStatut(STATUT_REJETEE));
        demandeAchatRepository.save(demande);

        BonDeLivraison bonDeLivraison = new BonDeLivraison();
        bonDeLivraison.setDateLivraison(LocalDateTime.now());
        bonDeLivraison.setDepartement(demande.getDepartement());
        bonDeLivraison = bonDeLivraisonRepository.save(bonDeLivraison);

        BonDeLivraisonDetail detail = new BonDeLivraisonDetail();
        detail.setBonDeLivraison(bonDeLivraison);
        detail.setProduit(demande.getProduit());
        detail.setQuantite(quantiteManquante);
        bonDeLivraisonDetailRepository.save(detail);
    }

    private DemandeAchat creerDemandePourReliquat(DemandeAchat demande, int quantiteManquante) {
        BigDecimal totalEstimatif = demande.getTotalEstimatif();
        if (totalEstimatif == null) {
            throw new RegleMetierException("Le total estimatif de la demande est obligatoire.");
        }

        BigDecimal totalReliquat = totalEstimatif
                .multiply(BigDecimal.valueOf(quantiteManquante))
                .divide(demande.getQuantite(), 2, RoundingMode.HALF_UP);

        DemandeAchat reliquat = new DemandeAchat();
        reliquat.setTypeDemandeAchat(demande.getTypeDemandeAchat());
        reliquat.setProduit(demande.getProduit());
        reliquat.setQuantite(BigDecimal.valueOf(quantiteManquante));
        reliquat.setUnite(demande.getUnite());
        reliquat.setTotalEstimatif(totalReliquat);
        reliquat.setDepartement(demande.getDepartement());
        reliquat.setUtilisateur(demande.getUtilisateur());
        reliquat.setDateBesoin(demande.getDateBesoin());
        reliquat.setMotif(demande.getMotif());
        reliquat.setStatutDemandeAchat(getStatut(STATUT_EN_ATTENTE_VALIDATION));
        return reliquat;
    }

    private int toStockQuantity(BigDecimal quantite) {
        try {
            return quantite.intValueExact();
        } catch (ArithmeticException exception) {
            throw new RegleMetierException(
                    "Le stock est suivi en unités entières; la quantité demandée doit être entière.");
        }
    }

    private StatutDemandeAchat getStatut(long id) {
        return statutDemandeAchatRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Statut de demande d'achat #" + id + " introuvable"));
    }
}
