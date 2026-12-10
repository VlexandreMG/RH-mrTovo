package com.mrtovo.backend.achat.bloc4.service;

import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.*;
import com.mrtovo.backend.achat.bloc4.entity.*;
import com.mrtovo.backend.achat.bloc4.repository.*;
import com.mrtovo.backend.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class Bloc4ServiceTest {
    private BonCommandeRepository bcs;
    private BonReceptionRepository brs;
    private EvenementBloc4Repository events;
    private Bloc4Service service;

    @BeforeEach
    void setUp() {
        bcs = mock(BonCommandeRepository.class);
        brs = mock(BonReceptionRepository.class);
        events = mock(EvenementBloc4Repository.class);
        service = new Bloc4Service(bcs, brs, events, new ObjectMapper());
        when(brs.findAll()).thenReturn(new ArrayList<>());
        when(brs.findByBonCommandeId(1L)).thenReturn(new ArrayList<>());
        when(bcs.findByIdForUpdate(anyLong())).thenAnswer(invocation -> bcs.findById(invocation.getArgument(0)));
    }

    private BonCommande bc() {
        BonCommande bc = new BonCommande();
        bc.setId(1L);
        bc.setNumero("BC-1");
        bc.setFournisseur("Fournisseur test");
        bc.setProformaRef("PF-1");
        bc.setDaRef("DA-1");
        bc.setProformaValide(true);
        bc.setStatut("APPROUVE");
        bc.setStatutReception("NON_RECU");
        bc.setTaxes(BigDecimal.ZERO);

        LigneBonCommande ligne = new LigneBonCommande();
        ligne.setId(11L);
        ligne.setBonCommande(bc);
        ligne.setProduitRef("P-1");
        ligne.setDesignation("Produit test");
        ligne.setQuantite(new BigDecimal("100"));
        ligne.setPrixUnitaire(new BigDecimal("10"));
        bc.getLignes().add(ligne);
        return bc;
    }

    private BonReception br(BonCommande bc, String recue, String acceptee, String refusee, String surplus, String decision) {
        BonReception br = new BonReception();
        br.setId(21L);
        br.setBonCommande(bc);
        br.setStatut("BROUILLON");
        br.setArriveeLe(LocalDateTime.now());
        br.setReceptionnaire("Réceptionnaire test");

        LigneBonReception ligne = new LigneBonReception();
        ligne.setId(31L);
        ligne.setBonReception(br);
        ligne.setLigneCommande(bc.getLignes().get(0));
        ligne.setRecue(new BigDecimal(recue));
        ligne.setAcceptee(new BigDecimal(acceptee));
        ligne.setRefusee(new BigDecimal(refusee));
        ligne.setSurplus(new BigDecimal(surplus));
        ligne.setSurplusDecision(decision);
        ligne.setSurplusPrix(surplus.equals("0") ? null : new BigDecimal("12"));
        ligne.setSurplusDelai(surplus.equals("0") ? null : 30);
        br.getLignes().add(ligne);
        return br;
    }

    @Test
    void receptionPartielleAvecRefusDonneReliquat45EtStock55() {
        BonCommande bc = bc();
        BonReception br = br(bc, "60", "55", "5", "0", null);
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findById(21L)).thenReturn(Optional.of(br));
        when(brs.findByBonCommandeId(1L)).thenReturn(List.of(br));
        when(brs.findAll()).thenReturn(List.of(br));

        service.valider(21L);

        assertEquals("PARTIELLEMENT_RECU", bc.getStatutReception());
        assertEquals(new BigDecimal("45"), ((Map<?, ?>) ((List<?>) service.detail(1L).get("lignes")).get(0)).get("reliquat"));
        ArgumentCaptor<EvenementBloc4> captor = ArgumentCaptor.forClass(EvenementBloc4.class);
        verify(events, times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().stream().anyMatch(e -> e.getType().equals("STOCK_ENTREE") && e.getPayload().contains("55")));
        assertTrue(captor.getAllValues().stream().anyMatch(e -> e.getType().equals("FOURNISSEUR_RETOUR")));
    }

    @Test
    void surplusSansDecisionBloqueValidation() {
        BonCommande bc = bc();
        BonReception br = br(bc, "105", "100", "0", "5", null);
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findById(21L)).thenReturn(Optional.of(br));

        ApiException ex = assertThrows(ApiException.class, () -> service.valider(21L));
        assertEquals("SURPLUS_SANS_DECISION", ex.getCode());
    }

    @Test
    void quantiteAccepteeSuperieureAuReliquatEstRefusee() {
        BonCommande bc = bc();
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        Reception request = new Reception(LocalDateTime.now(), "BL-1", "Magasinier", "", List.of(
                new LigneReception(11L, new BigDecimal("101"), new BigDecimal("101"), BigDecimal.ZERO,
                        BigDecimal.ZERO, null, null, null)));

        ApiException ex = assertThrows(ApiException.class, () -> service.creerReception(1L, request));
        assertEquals("QUANTITE_DEPASSEE", ex.getCode());
    }

    @Test
    void bcAvecUnBrNePeutPasEtreAnnule() {
        BonCommande bc = bc();
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findByBonCommandeId(1L)).thenReturn(List.of(new BonReception()));

        ApiException ex = assertThrows(ApiException.class, () -> service.annuler(1L));
        assertEquals("BC_RECEPTIONNE", ex.getCode());
    }

    @Test
    void surplusRefuseExigeMotifEtProduitUneTraceRetour() {
        BonCommande bc = bc();
        BonReception br = br(bc, "105", "100", "0", "5", null);
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findById(21L)).thenReturn(Optional.of(br));
        when(brs.findAll()).thenReturn(List.of(br));
        when(brs.findByBonCommandeId(1L)).thenReturn(List.of(br));

        assertThrows(ApiException.class, () -> service.decider(21L, 31L, new DecisionSurplus(false, " "), "DG"));
        service.decider(21L, 31L, new DecisionSurplus(false, "Non commandé"), "DG");
        service.valider(21L);

        assertEquals("DG", br.getLignes().get(0).getDecisionPar());
        ArgumentCaptor<EvenementBloc4> captor = ArgumentCaptor.forClass(EvenementBloc4.class);
        verify(events, times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().stream().anyMatch(e -> e.getType().equals("FOURNISSEUR_RETOUR") && e.getPayload().contains("5")));
        assertTrue(captor.getAllValues().stream().noneMatch(e -> e.getType().equals("BLOC5_SURPLUS_ACCEPTE")));
    }

    @Test
    void surplusAccepteEstEmisSeparémentSansChangerTotalInitial() {
        BonCommande bc = bc();
        BonReception br = br(bc, "105", "100", "0", "5", null);
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findById(21L)).thenReturn(Optional.of(br));
        when(brs.findAll()).thenReturn(List.of(br));
        when(brs.findByBonCommandeId(1L)).thenReturn(List.of(br));
        service.decider(21L, 31L, new DecisionSurplus(true, null), "DG");
        BigDecimal totalInitial = bc.getTotalInitial();

        service.valider(21L);

        assertEquals(totalInitial, bc.getTotalInitial());
        ArgumentCaptor<EvenementBloc4> captor = ArgumentCaptor.forClass(EvenementBloc4.class);
        verify(events, times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().stream().anyMatch(e -> e.getType().equals("BLOC5_SURPLUS_ACCEPTE")
                && e.getPayload().contains("12") && e.getPayload().contains("30")));
        assertTrue(captor.getAllValues().stream().filter(e -> e.getType().equals("STOCK_ENTREE"))
                .findFirst().orElseThrow().getPayload().contains("5"));
    }
}
