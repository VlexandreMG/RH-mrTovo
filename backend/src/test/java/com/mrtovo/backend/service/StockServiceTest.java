package com.mrtovo.backend.service;

import com.mrtovo.backend.entity.BonDeLivraison;
import com.mrtovo.backend.entity.BonDeLivraisonDetail;
import com.mrtovo.backend.entity.DemandeAchat;
import com.mrtovo.backend.entity.Departement;
import com.mrtovo.backend.entity.Produit;
import com.mrtovo.backend.entity.StatutDemandeAchat;
import com.mrtovo.backend.entity.Stock;
import com.mrtovo.backend.entity.TypeDemandeAchat;
import com.mrtovo.backend.entity.Utilisateur;
import com.mrtovo.backend.exception.RegleMetierException;
import com.mrtovo.backend.repository.BonDeLivraisonDetailRepository;
import com.mrtovo.backend.repository.BonDeLivraisonRepository;
import com.mrtovo.backend.repository.DemandeAchatRepository;
import com.mrtovo.backend.repository.StatutDemandeAchatRepository;
import com.mrtovo.backend.repository.StockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StockServiceTest {

    private StockRepository stockRepository;
    private DemandeAchatRepository demandeAchatRepository;
    private StatutDemandeAchatRepository statutRepository;
    private BonDeLivraisonRepository bonDeLivraisonRepository;
    private BonDeLivraisonDetailRepository bonDeLivraisonDetailRepository;
    private StockService service;

    @BeforeEach
    void setUp() {
        stockRepository = mock(StockRepository.class);
        demandeAchatRepository = mock(DemandeAchatRepository.class);
        statutRepository = mock(StatutDemandeAchatRepository.class);
        bonDeLivraisonRepository = mock(BonDeLivraisonRepository.class);
        bonDeLivraisonDetailRepository = mock(BonDeLivraisonDetailRepository.class);
        service = new StockService(
                stockRepository,
                demandeAchatRepository,
                statutRepository,
                bonDeLivraisonRepository,
                bonDeLivraisonDetailRepository);
    }

    @Test
    void debiteLeStockEtPasseLaDemandeAuStatutDansLeStockQuandLaQuantiteSuffit() {
        DemandeAchat demande = demande("5");
        Stock stock = new Stock(demande.getProduit(), 8);
        when(demandeAchatRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(demande));
        when(stockRepository.findStockByProduitIdForUpdate(10L)).thenReturn(Optional.of(stock));
        when(statutRepository.findById(3L)).thenReturn(Optional.of(statut(3L)));

        service.checkStockForProduct(1L);

        assertEquals(3, stock.getQuantite());
        assertEquals(3L, demande.getStatutDemandeAchat().getId());
        verify(stockRepository).save(stock);
        verify(bonDeLivraisonRepository, never()).save(any(BonDeLivraison.class));
        verify(bonDeLivraisonDetailRepository, never()).save(any(BonDeLivraisonDetail.class));
    }

    @Test
    void creeUneDemandeEtUnBonPourLeReliquatQuandLeStockEstInsuffisant() {
        DemandeAchat demande = demande("10");
        Stock stock = new Stock(demande.getProduit(), 4);
        when(demandeAchatRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(demande));
        when(stockRepository.findStockByProduitIdForUpdate(10L)).thenReturn(Optional.of(stock));
        when(statutRepository.findById(1L)).thenReturn(Optional.of(statut(1L)));
        when(statutRepository.findById(5L)).thenReturn(Optional.of(statut(5L)));
        when(bonDeLivraisonRepository.save(any(BonDeLivraison.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.checkStockForProduct(1L);

        ArgumentCaptor<DemandeAchat> demandeCaptor = ArgumentCaptor.forClass(DemandeAchat.class);
        verify(demandeAchatRepository, org.mockito.Mockito.times(2)).save(demandeCaptor.capture());
        DemandeAchat reliquat = demandeCaptor.getAllValues().get(0);
        assertEquals(new BigDecimal("6"), reliquat.getQuantite());
        assertEquals(new BigDecimal("60.00"), reliquat.getTotalEstimatif());
        assertEquals(1L, reliquat.getStatutDemandeAchat().getId());
        assertEquals(5L, demande.getStatutDemandeAchat().getId());
        assertEquals(0, stock.getQuantite());

        ArgumentCaptor<BonDeLivraisonDetail> detailCaptor =
                ArgumentCaptor.forClass(BonDeLivraisonDetail.class);
        verify(bonDeLivraisonDetailRepository).save(detailCaptor.capture());
        assertEquals(6, detailCaptor.getValue().getQuantite());
    }

    @Test
    void refuseLesQuantitesFractionnairesCarLeStockEstEnUnitesEntieres() {
        DemandeAchat demande = demande("1.50");
        when(demandeAchatRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(demande));

        assertThrows(RegleMetierException.class, () -> service.checkStockForProduct(1L));

        verify(stockRepository, never()).findStockByProduitIdForUpdate(10L);
    }

    private static DemandeAchat demande(String quantite) {
        Produit produit = new Produit();
        produit.setId(10L);

        TypeDemandeAchat type = new TypeDemandeAchat();
        type.setId(20L);

        Departement departement = new Departement();
        departement.setIdDepartement(30L);

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setIdUtilisateur(40L);

        DemandeAchat demande = new DemandeAchat();
        demande.setId(1L);
        demande.setTypeDemandeAchat(type);
        demande.setProduit(produit);
        demande.setQuantite(new BigDecimal(quantite));
        demande.setTotalEstimatif(new BigDecimal("100.00"));
        demande.setDepartement(departement);
        demande.setUtilisateur(utilisateur);
        demande.setDateBesoin(LocalDate.of(2026, 12, 20));
        demande.setMotif("Test stock");
        demande.setStatutDemandeAchat(statut(2L));
        return demande;
    }

    private static StatutDemandeAchat statut(Long id) {
        StatutDemandeAchat statut = new StatutDemandeAchat();
        statut.setId(id);
        return statut;
    }
}
