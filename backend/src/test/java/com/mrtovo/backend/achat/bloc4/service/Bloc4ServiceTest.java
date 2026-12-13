package com.mrtovo.backend.achat.bloc4.service;

import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.*;
import com.mrtovo.backend.achat.bloc4.entity.*;
import com.mrtovo.backend.achat.bloc4.repository.*;
import com.mrtovo.backend.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class Bloc4ServiceTest {
    private BonCommandeRepository bcs;
    private BonReceptionRepository brs;
    private AvenantBonCommandeRepository avenants;
    private EvenementBloc4Repository events;
    private ProformaValideePort proformas;
    private Bloc4Service service;

    @BeforeEach
    void setUp() {
        bcs = mock(BonCommandeRepository.class);
        brs = mock(BonReceptionRepository.class);
        avenants = mock(AvenantBonCommandeRepository.class);
        events = mock(EvenementBloc4Repository.class);
        proformas = mock(ProformaValideePort.class);
        service = new Bloc4Service(bcs, brs, avenants, events, proformas, new ObjectMapper());
        ReflectionTestUtils.setField(service, "confirmationBudgetRequise", true);
        when(brs.findByBonCommandeId(anyLong())).thenReturn(new ArrayList<>());
        when(brs.cumulsAcceptesBC(anyLong())).thenReturn(List.of());
        when(brs.cumulsAcceptesTousBC()).thenReturn(List.of());
        when(avenants.findByBonCommandeIdOrderByVersionCible(anyLong())).thenReturn(List.of());
        when(bcs.findByIdForUpdate(anyLong())).thenAnswer(invocation -> bcs.findById(invocation.getArgument(0)));
        when(bcs.save(any(BonCommande.class))).thenAnswer(invocation -> {
            BonCommande saved = invocation.getArgument(0);
            if (saved.getId() == null) saved.setId(99L);
            return saved;
        });
        when(brs.save(any(BonReception.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(avenants.save(any(AvenantBonCommande.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(events.save(any(EvenementBloc4.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private BonCommande bc() {
        BonCommande bc = new BonCommande();
        bc.setId(1L);
        bc.setNumero("BC-2026-000001");
        bc.setFournisseur("Fournisseur test");
        bc.setProformaRef("PF-1");
        bc.setDaRef("DA-1");
        bc.setProformaValide(true);
        bc.setStatut("APPROUVE");
        bc.setStatutReception("NON_RECU");
        bc.setTauxTva(new BigDecimal("20"));

        LigneBonCommande line = new LigneBonCommande();
        line.setId(11L);
        line.setBonCommande(bc);
        line.setSourceLigneRef("PF-L1");
        line.setProduitRef("P-1");
        line.setDesignation("Produit test");
        line.setQuantite(new BigDecimal("100"));
        line.setPrixUnitaire(new BigDecimal("10"));
        bc.getLignes().add(line);
        return bc;
    }

    private BonReception br(BonCommande bc, String recue, String acceptee, String refusee, String surplus, String decision) {
        BonReception br = new BonReception();
        br.setId(21L);
        br.setBonCommande(bc);
        br.setStatut("BROUILLON");
        br.setArriveeLe(LocalDateTime.now());
        br.setReceptionnaire("rh.user");

        LigneBonReception line = new LigneBonReception();
        line.setId(31L);
        line.setBonReception(br);
        line.setLigneCommande(bc.getLignes().get(0));
        line.setRecue(new BigDecimal(recue));
        line.setAcceptee(new BigDecimal(acceptee));
        line.setRefusee(new BigDecimal(refusee));
        line.setSurplus(new BigDecimal(surplus));
        line.setSurplusDecision(decision);
        line.setSurplusPrix(surplus.equals("0") ? null : new BigDecimal("12"));
        line.setSurplusDelai(surplus.equals("0") ? null : 30);
        br.getLignes().add(line);
        return br;
    }

    private CumulAccepteProjection cumul(Long ligneId, String quantite) {
        return new CumulAccepteProjection() {
            @Override public Long getBonCommandeId() { return 1L; }
            @Override public Long getLigneCommandeId() { return ligneId; }
            @Override public BigDecimal getQuantiteAcceptee() { return new BigDecimal(quantite); }
        };
    }

    @Test
    void generationBcChargeLaSourceParReferenceEtNeProduitPasDeMouvementStock() {
        ProformaValide fixture = new ProformaValide("Fournisseur", "PF-2", "DA-2", true,
                LocalDate.of(2026, 12, 20), 30, new BigDecimal("20"), null, "Conditions",
                List.of(new LigneProforma("PF-L1", "P-2", "Produit", new BigDecimal("3"),
                        new BigDecimal("12"), "pièce")));
        when(proformas.chargerValidee("PF-2")).thenReturn(fixture);
        when(bcs.existsByProformaRefAndStatutNot("PF-2", "ANNULE")).thenReturn(false);

        Map<String, Object> result = service.creer(new CreerBonCommande("PF-2"), "rh.user");

        verify(proformas).chargerValidee("PF-2");
        assertEquals("PF-2", result.get("proformaRef"));
        assertEquals("DA-2", result.get("daRef"));
        assertEquals(new BigDecimal("36.00"), result.get("montantHT"));
        assertEquals(new BigDecimal("7.20"), result.get("montantTva"));
        @SuppressWarnings("unchecked")
        Map<String, Object> line = (Map<String, Object>) ((List<?>) result.get("lignes")).get(0);
        assertEquals("PF-L1", line.get("sourceLigneRef"));
        verify(events, never()).save(any(EvenementBloc4.class));
    }

    @Test
    void unProformaNonValideSelonLePortNeGenerePasDeBc() {
        when(proformas.chargerValidee("PF-X")).thenReturn(new ProformaValide("Fournisseur", "PF-X", "DA-X", false,
                null, 30, BigDecimal.ZERO, null, null,
                List.of(new LigneProforma("L1", "P1", "Article", BigDecimal.ONE, BigDecimal.ONE, "u"))));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.creer(new CreerBonCommande("PF-X"), "rh.user"));

        assertEquals("PROFORMA_NON_VALIDEE", ex.getCode());
        verify(bcs, never()).save(any(BonCommande.class));
    }

    @Test
    void budgetFinancePuisEmissionAchatRespectentLesDeuxEtapes() {
        BonCommande bc = bc();
        bc.setStatut("EN_ATTENTE_BUDGET");
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));

        Map<String, Object> budget = service.budget(1L, new Budget(true, "Crédit confirmé"), "finance.user");
        Map<String, Object> emission = service.approuver(1L, "rh.user");

        assertEquals("A_APPROUVER", budget.get("statut"));
        assertEquals("APPROUVE", emission.get("statut"));
        assertEquals("finance.user", emission.get("budgetAuteur"));
        assertEquals("rh.user", emission.get("approuvePar"));
    }

    @Test
    void avenantCreeUneNouvelleVersionSeulementApresDecisionBudgetFinance() {
        BonCommande bc = bc();
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        Avenant request = new Avenant("Ajustement quantité", null, null, new BigDecimal("20"),
                "Condition mise à jour", List.of(new LigneAvenant(11L, new BigDecimal("110"), new BigDecimal("10"))));

        service.proposerAvenant(1L, request, "rh.user");

        ArgumentCaptor<AvenantBonCommande> captor = ArgumentCaptor.forClass(AvenantBonCommande.class);
        verify(avenants).save(captor.capture());
        AvenantBonCommande proposed = captor.getValue();
        assertEquals("EN_ATTENTE_FINANCE", proposed.getStatut());
        assertEquals(2, proposed.getVersionCible());
        assertEquals("rh.user", proposed.getCreePar());
        assertTrue(proposed.getSnapshot().contains("110"));
        assertEquals(100, bc.getLignes().get(0).getQuantite().intValue());

        proposed.setId(77L);
        when(avenants.findById(77L)).thenReturn(Optional.of(proposed));
        service.deciderAvenant(77L, new DecisionAvenant(true, "Budget confirmé"), "finance.user");

        assertEquals("APPROUVE", proposed.getStatut());
        assertEquals("finance.user", proposed.getDecidePar());
        assertEquals(2, bc.getVersion());
        assertEquals(110, bc.getLignes().get(0).getQuantite().intValue());
        assertEquals(new BigDecimal("1320.00"), bc.getTotalInitial());
    }

    @Test
    void receptionPartielleAvecRefusDonneReliquat45EtStock55() {
        BonCommande bc = bc();
        BonReception br = br(bc, "60", "55", "5", "0", null);
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findById(21L)).thenReturn(Optional.of(br));
        when(brs.cumulsAcceptesBC(1L)).thenReturn(List.of(), List.of(cumul(11L, "55")));
        when(brs.findByBonCommandeId(1L)).thenReturn(List.of(br));

        service.valider(21L, "rh.user");

        assertEquals("PARTIELLEMENT_RECU", bc.getStatutReception());
        assertEquals("rh.user", br.getValidePar());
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

        ApiException ex = assertThrows(ApiException.class, () -> service.valider(21L, "rh.user"));
        assertEquals("SURPLUS_SANS_DECISION", ex.getCode());
    }

    @Test
    void quantiteAccepteeSuperieureAuReliquatEstRefusee() {
        BonCommande bc = bc();
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.cumulsAcceptesBC(1L)).thenReturn(List.of(cumul(11L, "100")));
        Reception request = new Reception("BL-1", "", List.of(
                new LigneReception(11L, new BigDecimal("101"), new BigDecimal("101"), BigDecimal.ZERO,
                        BigDecimal.ZERO, null, null, null)));

        ApiException ex = assertThrows(ApiException.class, () -> service.creerReception(1L, request, "rh.user"));
        assertEquals("QUANTITE_DEPASSEE", ex.getCode());
    }

    @Test
    void bcAvecUnBrNePeutPasEtreAnnule() {
        BonCommande bc = bc();
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.existsByBonCommandeId(1L)).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class, () -> service.annuler(1L, "rh.user", "Erreur"));
        assertEquals("BC_RECEPTIONNE", ex.getCode());
    }

    @Test
    void surplusRefuseExigeMotifEtProduitUneTraceRetour() {
        BonCommande bc = bc();
        BonReception br = br(bc, "105", "100", "0", "5", null);
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findById(21L)).thenReturn(Optional.of(br));
        when(brs.cumulsAcceptesBC(1L)).thenReturn(List.of(), List.of(cumul(11L, "100")));

        assertThrows(ApiException.class, () -> service.decider(21L, 31L, new DecisionSurplus(false, " "), "dg.user"));
        service.decider(21L, 31L, new DecisionSurplus(false, "Non commandé"), "dg.user");
        service.valider(21L, "rh.user");

        assertEquals("dg.user", br.getLignes().get(0).getDecisionPar());
        ArgumentCaptor<EvenementBloc4> captor = ArgumentCaptor.forClass(EvenementBloc4.class);
        verify(events, times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().stream().anyMatch(e -> e.getType().equals("FOURNISSEUR_RETOUR") && e.getPayload().contains("5")));
        assertTrue(captor.getAllValues().stream().noneMatch(e -> e.getType().equals("BLOC5_SURPLUS_ACCEPTE")));
    }

    @Test
    void surplusAccepteProduitMontantDistinctSansModifierLeTotalInitial() {
        BonCommande bc = bc();
        BonReception br = br(bc, "105", "100", "0", "5", null);
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findById(21L)).thenReturn(Optional.of(br));
        when(brs.cumulsAcceptesBC(1L)).thenReturn(List.of(), List.of(cumul(11L, "100")));
        service.decider(21L, 31L, new DecisionSurplus(true, null), "dg.user");
        BigDecimal initial = bc.getTotalInitial();

        service.valider(21L, "rh.user");

        assertEquals(initial, bc.getTotalInitial());
        ArgumentCaptor<EvenementBloc4> captor = ArgumentCaptor.forClass(EvenementBloc4.class);
        verify(events, times(2)).save(captor.capture());
        EvenementBloc4 finance = captor.getAllValues().stream().filter(e -> e.getType().equals("BLOC5_SURPLUS_ACCEPTE")).findFirst().orElseThrow();
        assertTrue(finance.getPayload().contains("60.00"));
        assertTrue(finance.getPayload().contains("72.00"));
        assertTrue(finance.getPayload().contains("delaiPaiementJours"));
        when(brs.findByBonCommandeId(1L)).thenReturn(List.of(br));
        Map<String, Object> detail = service.detail(1L);
        assertEquals(new BigDecimal("1200.00"), detail.get("totalInitial"));
        assertEquals(new BigDecimal("72.00"), detail.get("montantSurplusAccepte"));
        assertEquals(new BigDecimal("1272.00"), detail.get("totalAPayer"));
    }

    @Test
    void surplusEstCalculeApresExclusionDesArticlesRefuses() {
        BonCommande bc = bc();
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.cumulsAcceptesBC(1L)).thenReturn(List.of(cumul(11L, "55")));
        Reception request = new Reception("BL-2", "Surplus constaté", List.of(
                new LigneReception(11L, new BigDecimal("60"), new BigDecimal("45"), new BigDecimal("5"),
                        new BigDecimal("10"), new BigDecimal("12"), 30, "Surplus constaté")));

        Map<String, Object> result = service.creerReception(1L, request, "rh.user");

        @SuppressWarnings("unchecked")
        Map<String, Object> line = (Map<String, Object>) ((List<?>) result.get("lignes")).get(0);
        assertEquals(new BigDecimal("10"), line.get("surplus"));
        assertEquals("rh.user", result.get("receptionnaire"));
    }

    @Test
    void plusieursBrCumulentJusquAuReliquatNulEtAuStatutEntierementRecu() {
        BonCommande bc = bc();
        BonReception br = br(bc, "45", "45", "0", "0", null);
        br.setId(22L);
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.findById(22L)).thenReturn(Optional.of(br));
        when(brs.cumulsAcceptesBC(1L)).thenReturn(List.of(cumul(11L, "55")), List.of(cumul(11L, "100")));

        service.valider(22L, "rh.user");

        assertEquals("ENTIEREMENT_RECU", bc.getStatutReception());
        assertEquals("rh.user", br.getValidePar());
    }

    @Test
    void listeBcUtiliseUnAgregatEtNeChargePasTousLesBr() {
        BonCommande bc = bc();
        when(bcs.findAll()).thenReturn(List.of(bc));
        when(brs.cumulsAcceptesTousBC()).thenReturn(List.of(cumul(11L, "55")));

        List<Map<String, Object>> result = service.lister();

        assertEquals(1, result.size());
        verify(brs, never()).findAll();
        @SuppressWarnings("unchecked")
        Map<String, Object> line = (Map<String, Object>) ((List<?>) result.get(0).get("lignes")).get(0);
        assertEquals(new BigDecimal("45"), line.get("reliquat"));
    }

    @Test
    void decisionSurplusNePeutPasModifierUnBrDejaValide() {
        BonCommande bc = bc();
        BonReception br = br(bc, "105", "100", "0", "5", null);
        br.setStatut("VALIDE");
        when(brs.findById(21L)).thenReturn(Optional.of(br));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.decider(21L, 31L, new DecisionSurplus(true, null), "dg.user"));
        assertEquals("BR_DEJA_VALIDE", ex.getCode());
    }

    @Test
    void decisionSurplusEstRefuseeQuandLeBcNestPlusApprouve() {
        BonCommande bc = bc();
        bc.setStatut("CLOTURE");
        BonReception br = br(bc, "105", "100", "0", "5", null);
        when(brs.findById(21L)).thenReturn(Optional.of(br));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.decider(21L, 31L, new DecisionSurplus(true, null), "dg.user"));
        assertEquals("BC_INVALIDE", ex.getCode());
    }

    @Test
    void bcAnnuleNePeutPasRecevoirDeBrEtAnnulationTraceMotifAuteurDate() {
        BonCommande bc = bc();
        bc.setStatut("ANNULE");
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        Reception request = new Reception("BL-1", "", List.of(
                new LigneReception(11L, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, null, null, null)));

        assertEquals("BC_INVALIDE", assertThrows(ApiException.class,
                () -> service.creerReception(1L, request, "rh.user")).getCode());

        bc.setStatut("EN_ATTENTE_BUDGET");
        Map<String, Object> result = service.annuler(1L, "rh.user", "Commande erronée");
        assertEquals("rh.user", result.get("annulePar"));
        assertEquals("Commande erronée", result.get("annuleMotif"));
        assertNotNull(result.get("annuleLe"));
    }

    @Test
    void clotureEstAutoriseeUniquementQuandLeReliquatEstNul() {
        BonCommande bc = bc();
        when(bcs.findById(1L)).thenReturn(Optional.of(bc));
        when(brs.cumulsAcceptesBC(1L)).thenReturn(List.of(), List.of(cumul(11L, "100")));

        assertEquals("RELIQUAT_NON_NUL", assertThrows(ApiException.class,
                () -> service.cloturer(1L, "rh.user")).getCode());
        Map<String, Object> result = service.cloturer(1L, "rh.user");
        assertEquals("CLOTURE", result.get("statut"));
        assertEquals("rh.user", result.get("cloturePar"));
        assertNotNull(result.get("clotureLe"));
    }
}
