package com.mrtovo.backend.achat.bloc4.service;

import tools.jackson.databind.ObjectMapper;
import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.*;
import com.mrtovo.backend.achat.bloc4.entity.*;
import com.mrtovo.backend.exception.ApiException;
import com.mrtovo.backend.achat.bloc4.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class Bloc4ServiceTest {
 private BonCommandeRepository bcs; private BonReceptionRepository brs; private EvenementBloc4Repository events; private Bloc4Service service;
 @BeforeEach void setUp(){bcs=mock(BonCommandeRepository.class);brs=mock(BonReceptionRepository.class);events=mock(EvenementBloc4Repository.class);service=new Bloc4Service(bcs,brs,events,new ObjectMapper());when(brs.findAll()).thenReturn(new ArrayList<>());when(brs.findByBonCommandeId(1L)).thenReturn(new ArrayList<>());}
 private BonCommande bc(){BonCommande b=new BonCommande();b.setId(1L);b.setNumero("BC-1");b.setFournisseur("Fournisseur");b.setProformaRef("PF-1");b.setDaRef("DA-1");b.setProformaValide(true);b.setStatut("APPROUVE");b.setStatutReception("NON_RECU");b.setTaxes(BigDecimal.ZERO);LigneBonCommande l=new LigneBonCommande();l.setId(11L);l.setBonCommande(b);l.setProduitRef("P-1");l.setDesignation("Produit");l.setQuantite(new BigDecimal("100"));l.setPrixUnitaire(new BigDecimal("10"));b.getLignes().add(l);return b;}
 private BonReception reception(BonCommande b,BigDecimal rec,BigDecimal acc,BigDecimal ref,BigDecimal surplus,String decision){BonReception br=new BonReception();br.setId(21L);br.setBonCommande(b);br.setStatut("BROUILLON");br.setArriveeLe(LocalDateTime.now());br.setReceptionnaire("Réceptionnaire");LigneBonReception l=new LigneBonReception();l.setId(31L);l.setBonReception(br);l.setLigneCommande(b.getLignes().get(0));l.setRecue(rec);l.setAcceptee(acc);l.setRefusee(ref);l.setSurplus(surplus);l.setSurplusDecision(decision);l.setSurplusPrix(surplus.signum()>0?new BigDecimal("12"):null);l.setSurplusDelai(surplus.signum()>0?30:null);br.getLignes().add(l);return br;}
 @Test void partielleRefusDonneReliquat45EtStock55(){BonCommande b=bc();BonReception br=reception(b,new BigDecimal("60"),new BigDecimal("55"),new BigDecimal("5"),BigDecimal.ZERO,null);when(bcs.findById(1L)).thenReturn(Optional.of(b));when(brs.save(any())).thenAnswer(i->i.getArgument(0));when(brs.findById(21L)).thenReturn(Optional.of(br));when(brs.findByBonCommandeId(1L)).thenReturn(List.of(br));when(brs.findAll()).thenReturn(List.of(br));service.valider(21L);assertEquals("PARTIELLEMENT_RECU",b.getStatutReception());assertEquals(new BigDecimal("45"),((Map<?,?>)((List<?>)service.detail(1L).get("lignes")).get(0)).get("reliquat"));ArgumentCaptor<EvenementBloc4> event=ArgumentCaptor.forClass(EvenementBloc4.class);verify(events).save(event.capture());assertEquals("STOCK_ENTREE",event.getValue().getType());assertTrue(event.getValue().getPayload().contains("55"));}
 @Test void surplusSansDecisionBloqueLaValidation(){BonCommande b=bc();BonReception br=reception(b,new BigDecimal("105"),new BigDecimal("100"),BigDecimal.ZERO,new BigDecimal("5"),null);when(brs.findById(21L)).thenReturn(Optional.of(br));ApiException ex=assertThrows(ApiException.class,()->service.valider(21L));assertEquals("SURPLUS_SANS_DECISION",ex.getCode());}
 @Test void depassementQuantiteAccepteeOrdinaireEstRefuse(){BonCommande b=bc();when(bcs.findById(1L)).thenReturn(Optional.of(b));Reception req=new Reception(LocalDateTime.now(),"BL-1","Magasinier","",List.of(new LigneReception(11L,new BigDecimal("101"),new BigDecimal("101"),BigDecimal.ZERO,BigDecimal.ZERO,null,null,null)));ApiException ex=assertThrows(ApiException.class,()->service.creerReception(1L,req));assertEquals("QUANTITE_DEPASSEE",ex.getCode());}
 @Test void bcAvecBrNePeutPasEtreAnnule(){BonCommande b=bc();when(bcs.findById(1L)).thenReturn(Optional.of(b));when(brs.findByBonCommandeId(1L)).thenReturn(List.of(new BonReception()));ApiException ex=assertThrows(ApiException.class,()->service.annuler(1L));assertEquals("BC_RECEPTIONNE",ex.getCode());}
 @Test void surplusRefuseExigeMotifEtGenereRetourTrace(){BonCommande b=bc();BonReception br=reception(b,new BigDecimal("105"),new BigDecimal("100"),BigDecimal.ZERO,new BigDecimal("5"),null);when(brs.findById(21L)).thenReturn(Optional.of(br));assertThrows(ApiException.class,()->service.decider(21L,31L,new DecisionSurplus(false," "),"DG"));service.decider(21L,31L,new DecisionSurplus(false,"Non commandé"),"DG");assertTrue(br.getLignes().get(0).isRetourTrace());assertEquals("DG",br.getLignes().get(0).getDecisionPar());}
 @Test void surplusAccepteEstEmisSeparémentSansChangerLeTotalInitial(){BonCommande b=bc();BonReception br=reception(b,new BigDecimal("105"),new BigDecimal("100"),BigDecimal.ZERO,new BigDecimal("5"),null);when(brs.findById(21L)).thenReturn(Optional.of(br));when(brs.findAll()).thenReturn(List.of(br));when(brs.findByBonCommandeId(1L)).thenReturn(List.of(br));service.decider(21L,31L,new DecisionSurplus(true,null),"DG");BigDecimal totalInitial=b.getTotalInitial();service.valider(21L);assertEquals(totalInitial,b.getTotalInitial());ArgumentCaptor<EvenementBloc4> captor=ArgumentCaptor.forClass(EvenementBloc4.class);verify(events,times(2)).save(captor.capture());assertTrue(captor.getAllValues().stream().anyMatch(e->e.getType().equals("BLOC5_SURPLUS_ACCEPTE")&&e.getPayload().contains("12")&&e.getPayload().contains("30")));assertTrue(captor.getAllValues().stream().filter(e->e.getType().equals("STOCK_ENTREE")).findFirst().orElseThrow().getPayload().contains("5"));}
}
