package com.mrtovo.backend.achat.bloc4.service;

import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.*;
import com.mrtovo.backend.achat.bloc4.entity.*;
import com.mrtovo.backend.achat.bloc4.repository.*;
import com.mrtovo.backend.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class Bloc4Service {
    private final BonCommandeRepository bcs;
    private final BonReceptionRepository brs;
    private final AvenantBonCommandeRepository avenants;
    private final EvenementBloc4Repository events;
    private final ProformaValideePort proformas;
    private final ObjectMapper json;

    @Value("${bloc4.budget.confirmation-requise:true}")
    private boolean confirmationBudgetRequise;

    public Bloc4Service(BonCommandeRepository bcs, BonReceptionRepository brs,
                        AvenantBonCommandeRepository avenants, EvenementBloc4Repository events,
                        ProformaValideePort proformas, ObjectMapper json) {
        this.bcs = bcs;
        this.brs = brs;
        this.avenants = avenants;
        this.events = events;
        this.proformas = proformas;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<ProformaValide> proformasValidees() {
        return proformas.listerValidees();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> lister() {
        Map<Long, Map<Long, BigDecimal>> cumuls = cumulsTousBC();
        return bcs.findAll().stream().map(b -> vue(b, cumuls.getOrDefault(b.getId(), Map.of()))).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detail(Long id) {
        BonCommande bc = bc(id);
        return vue(bc, cumulsBC(id));
    }

    @Transactional
    public Map<String, Object> creer(CreerBonCommande request, String auteur) {
        ProformaValide p = proformas.chargerValidee(request.proformaRef());
        if (!p.validee()) throw ApiException.conflit("PROFORMA_NON_VALIDEE", "Le pro-forma source n'est pas validé dans le Bloc 3.");
        if (bcs.existsByProformaRefAndStatutNot(p.proformaRef(), "ANNULE")) {
            throw ApiException.conflit("BC_EXISTANT", "Un bon de commande existe déjà pour ce pro-forma.");
        }
        if (p.delaiPaiement() != null && p.delaiPaiement() < 0) {
            throw ApiException.badRequest("DELAI_INVALIDE", "Le délai de paiement doit être positif ou nul.");
        }

        BonCommande bc = new BonCommande();
        bc.setFournisseur(p.fournisseur());
        bc.setProformaRef(p.proformaRef());
        bc.setDaRef(p.daRef());
        bc.setProformaValide(true);
        bc.setDateLivraison(p.dateLivraison());
        bc.setDelaiPaiement(p.delaiPaiement());
        bc.setTauxTva(p.tauxTva());
        bc.setTaxes(p.taxes());
        bc.setConditions(p.conditions());
        bc.setCreePar(auteur);
        if (!confirmationBudgetRequise) bc.setStatut("A_APPROUVER");

        for (LigneProforma source : p.lignes()) {
            if (source.quantite() == null || source.quantite().signum() <= 0
                    || source.prixUnitaire() == null || source.prixUnitaire().signum() < 0) {
                throw ApiException.badRequest("LIGNE_INVALIDE", "Quantité ou prix de ligne invalide dans le pro-forma source.");
            }
            LigneBonCommande ligne = new LigneBonCommande();
            ligne.setBonCommande(bc);
            ligne.setSourceLigneRef(source.ligneRef());
            ligne.setProduitRef(source.produitRef());
            ligne.setDesignation(source.designation());
            ligne.setQuantite(source.quantite());
            ligne.setPrixUnitaire(source.prixUnitaire());
            ligne.setUnite(source.unite());
            bc.getLignes().add(ligne);
        }
        if (bc.getLignes().isEmpty()) throw ApiException.badRequest("BC_SANS_LIGNE", "Le pro-forma source ne contient aucune ligne.");
        BonCommande saved = bcs.save(bc);
        return vue(saved, Map.of());
    }

    @Transactional
    public Map<String, Object> budget(Long id, Budget request, String auteur) {
        BonCommande bc = bcVerrouille(id);
        actif(bc);
        if (!confirmationBudgetRequise) {
            throw ApiException.conflit("CONTROLE_BUDGET_DESACTIVE", "La confirmation budgétaire est désactivée par configuration.");
        }
        if (!"EN_ATTENTE_BUDGET".equals(bc.getStatut())) {
            throw ApiException.conflit("ETAT_BC", "Le contrôle budgétaire est déjà traité.");
        }
        bc.setBudgetDisponible(request.disponible());
        bc.setBudgetAuteur(auteur);
        bc.setBudgetDate(LocalDateTime.now());
        bc.setStatut(Boolean.TRUE.equals(request.disponible()) ? "A_APPROUVER" : "BUDGET_REFUSE");
        return vue(bcs.save(bc), cumulsBC(id));
    }

    /** The purchasing role issues the BC after Finance has confirmed its budget. */
    @Transactional
    public Map<String, Object> approuver(Long id, String auteur) {
        BonCommande bc = bcVerrouille(id);
        actif(bc);
        boolean budgetOk = !confirmationBudgetRequise || Boolean.TRUE.equals(bc.getBudgetDisponible());
        if (!"A_APPROUVER".equals(bc.getStatut()) || !budgetOk) {
            throw ApiException.conflit("BUDGET_NON_CONFIRME", "La Finance doit confirmer la disponibilité budgétaire avant l'émission du BC.");
        }
        bc.setStatut("APPROUVE");
        bc.setApprouvePar(auteur);
        bc.setApprouveLe(LocalDateTime.now());
        return vue(bcs.save(bc), cumulsBC(id));
    }

    @Transactional
    public Map<String, Object> annuler(Long id, String auteur, String motif) {
        BonCommande bc = bcVerrouille(id);
        if (brs.existsByBonCommandeId(id)) {
            throw ApiException.conflit("BC_RECEPTIONNE", "Un BC avec au moins un BR ne peut pas être annulé.");
        }
        actif(bc);
        if ("CLOTURE".equals(bc.getStatut())) throw ApiException.conflit("BC_CLOTURE", "Un BC clôturé ne peut pas être annulé.");
        bc.setStatut("ANNULE");
        bc.setAnnulePar(auteur);
        bc.setAnnuleLe(LocalDateTime.now());
        bc.setAnnuleMotif(motif.trim());
        return vue(bcs.save(bc), Map.of());
    }

    @Transactional
    public Map<String, Object> cloturer(Long id, String auteur) {
        BonCommande bc = bcVerrouille(id);
        actif(bc);
        if (!"APPROUVE".equals(bc.getStatut())) throw ApiException.conflit("BC_INVALIDE", "Seul un BC approuvé peut être clôturé.");
        Map<Long, BigDecimal> cumuls = cumulsBC(id);
        if (bc.getLignes().stream().anyMatch(l -> reliquat(l, cumuls).signum() > 0)) {
            throw ApiException.conflit("RELIQUAT_NON_NUL", "Le BC ne peut être clôturé tant qu'une ligne conserve un reliquat.");
        }
        bc.setStatut("CLOTURE");
        bc.setCloturePar(auteur);
        bc.setClotureLe(LocalDateTime.now());
        return vue(bcs.save(bc), cumuls);
    }

    @Transactional
    public Map<String, Object> creerReception(Long id, Reception request, String auteur) {
        BonCommande bc = bcVerrouille(id);
        if (!"APPROUVE".equals(bc.getStatut())) {
            throw ApiException.conflit("BC_INVALIDE", "Un BR ne peut être créé que pour un BC approuvé et non annulé.");
        }
        BonReception br = new BonReception();
        br.setBonCommande(bc);
        br.setNumeroBl(request.numeroBl());
        br.setArriveeLe(LocalDateTime.now());
        br.setReceptionnaire(auteur);
        br.setCreePar(auteur);
        br.setObservations(request.observations());

        Map<Long, BigDecimal> cumuls = cumulsBC(id);
        Set<Long> lignesVues = new HashSet<>();
        for (LigneReception source : request.lignes()) {
            LigneBonCommande ligne = bc.getLignes().stream()
                    .filter(x -> x.getId().equals(source.ligneCommandeId())).findFirst()
                    .orElseThrow(() -> ApiException.badRequest("LIGNE_BC_INCONNUE", "Chaque ligne du BR doit référencer une ligne de ce BC."));
            if (!lignesVues.add(ligne.getId())) throw ApiException.badRequest("LIGNE_DUPLIQUEE", "Une ligne de BC ne peut apparaître qu'une fois par BR.");

            BigDecimal surplus = nz(source.surplus());
            if (source.recue().signum() <= 0 || source.acceptee().signum() < 0 || source.refusee().signum() < 0
                    || surplus.signum() < 0 || source.acceptee().add(source.refusee()).add(surplus).compareTo(source.recue()) != 0) {
                throw ApiException.badRequest("QUANTITES_INVALIDES", "La quantité reçue doit être égale aux quantités acceptées, refusées et au surplus.");
            }
            BigDecimal reste = reliquat(ligne, cumuls);
            if (source.acceptee().compareTo(reste) > 0) {
                throw ApiException.conflit("QUANTITE_DEPASSEE", "Les quantités acceptées ordinaires dépassent le reliquat de la ligne BC.");
            }
            BigDecimal surplusAttendu = source.recue().subtract(source.refusee()).subtract(reste).max(BigDecimal.ZERO);
            if (surplus.compareTo(surplusAttendu) != 0) {
                throw ApiException.badRequest("SURPLUS_INCOHERENT", "Le surplus doit correspondre à la quantité acceptée au-delà du reliquat, après exclusion des refus.");
            }
            if ((source.refusee().signum() > 0 || surplus.signum() > 0)
                    && blank(source.observations()) && blank(request.observations())) {
                throw ApiException.badRequest("OBSERVATION_REQUISE", "Décrivez les articles refusés ou le surplus dans les observations.");
            }
            if (surplus.signum() > 0 && (source.surplusPrix() == null || source.surplusPrix().signum() < 0
                    || source.surplusDelai() == null || source.surplusDelai() < 0)) {
                throw ApiException.badRequest("SURPLUS_INCOMPLET", "Prix unitaire et délai de paiement du surplus sont obligatoires.");
            }
            LigneBonReception ligneBr = new LigneBonReception();
            ligneBr.setBonReception(br);
            ligneBr.setLigneCommande(ligne);
            ligneBr.setRecue(source.recue());
            ligneBr.setAcceptee(source.acceptee());
            ligneBr.setRefusee(source.refusee());
            ligneBr.setSurplus(surplus);
            ligneBr.setSurplusPrix(source.surplusPrix());
            ligneBr.setSurplusDelai(source.surplusDelai());
            ligneBr.setObservations(source.observations());
            br.getLignes().add(ligneBr);
        }
        return vueReception(brs.save(br));
    }

    @Transactional
    public Map<String, Object> decider(Long brId, Long ligneId, DecisionSurplus decision, String auteur) {
        BonReception br = br(brId);
        if (!"APPROUVE".equals(br.getBonCommande().getStatut())) {
            throw ApiException.conflit("BC_INVALIDE", "La décision sur surplus exige un BC toujours approuvé.");
        }
        if (!"BROUILLON".equals(br.getStatut())) {
            throw ApiException.conflit("BR_DEJA_VALIDE", "Une décision de surplus ne peut être enregistrée que sur un BR brouillon.");
        }
        LigneBonReception ligne = br.getLignes().stream().filter(x -> x.getId().equals(ligneId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Ligne BR introuvable."));
        if (ligne.getSurplus().signum() == 0) throw ApiException.badRequest("SANS_SURPLUS", "Cette ligne ne comporte pas de surplus.");
        if (ligne.getSurplusDecision() != null) throw ApiException.conflit("DECISION_EXISTANTE", "La décision sur ce surplus est déjà enregistrée.");
        if (!Boolean.TRUE.equals(decision.accepter()) && blank(decision.motif())) {
            throw ApiException.badRequest("MOTIF_REQUIS", "Le refus du surplus exige un motif.");
        }
        ligne.setSurplusDecision(Boolean.TRUE.equals(decision.accepter()) ? "ACCEPTE" : "REFUSE");
        ligne.setSurplusMotif(decision.motif());
        ligne.setDecisionPar(auteur);
        ligne.setDecisionLe(LocalDateTime.now());
        if ("REFUSE".equals(ligne.getSurplusDecision())) ligne.setRetourTrace(true);
        brs.save(br);
        return vueReception(br);
    }

    @Transactional
    public Map<String, Object> valider(Long id, String auteur) {
        BonReception br = br(id);
        BonCommande bc = bcVerrouille(br.getBonCommande().getId());
        if (!"APPROUVE".equals(bc.getStatut())) throw ApiException.conflit("BC_INVALIDE", "Le BR dépend d'un BC non approuvé.");
        if (!"BROUILLON".equals(br.getStatut())) throw ApiException.conflit("BR_DEJA_VALIDE", "Ce BR a déjà été validé.");
        if (br.getLignes().stream().anyMatch(l -> l.getSurplus().signum() > 0 && l.getSurplusDecision() == null)) {
            throw ApiException.conflit("SURPLUS_SANS_DECISION", "La Direction doit décider de chaque surplus avant validation du BR.");
        }
        Map<Long, BigDecimal> cumuls = cumulsBC(bc.getId());
        for (LigneBonReception ligne : br.getLignes()) {
            BigDecimal total = cumuls.getOrDefault(ligne.getLigneCommande().getId(), BigDecimal.ZERO).add(ligne.getAcceptee());
            if (total.compareTo(ligne.getLigneCommande().getQuantite()) > 0) {
                throw ApiException.conflit("QUANTITE_DEPASSEE", "Le cumul des quantités acceptées dépasse la quantité commandée.");
            }
        }

        List<Map<String, Object>> entrees = new ArrayList<>();
        List<Map<String, Object>> retours = new ArrayList<>();
        List<Map<String, Object>> finances = new ArrayList<>();
        for (LigneBonReception ligne : br.getLignes()) {
            Map<String, Object> base = payloadLigne(ligne);
            if (ligne.getAcceptee().signum() > 0) {
                Map<String, Object> entree = new LinkedHashMap<>(base);
                entree.put("typeLigne", "BC");
                entree.put("quantite", ligne.getAcceptee());
                entrees.add(entree);
            }
            BigDecimal quantiteRetour = ligne.getRefusee();
            if (quantiteRetour.signum() > 0) {
                Map<String, Object> retour = new LinkedHashMap<>(base);
                retour.put("quantite", quantiteRetour);
                retour.put("motif", nonBlank(ligne.getObservations(), br.getObservations()));
                retours.add(retour);
                ligne.setRetourTrace(true);
            }
            if ("ACCEPTE".equals(ligne.getSurplusDecision())) {
                Map<String, Object> surplus = new LinkedHashMap<>(base);
                surplus.put("typeLigne", "SURPLUS_ACCEPTE");
                surplus.put("quantite", ligne.getSurplus());
                surplus.put("prixUnitaire", ligne.getSurplusPrix());
                surplus.put("delaiPaiementJours", ligne.getSurplusDelai());
                entrees.add(surplus);

                Map<String, Object> finance = new LinkedHashMap<>(surplus);
                BigDecimal montantHt = montant(ligne.getSurplus(), ligne.getSurplusPrix());
                BigDecimal montantTva = taxe(montantHt, bc.getTauxTva());
                finance.put("bcId", bc.getId());
                finance.put("numeroBc", bc.getNumero());
                finance.put("brId", br.getId());
                finance.put("montantHT", montantHt);
                finance.put("tauxTva", bc.getTauxTva());
                finance.put("montantTva", montantTva);
                finance.put("montantTTC", montantHt.add(montantTva));
                finances.add(finance);
            } else if ("REFUSE".equals(ligne.getSurplusDecision())) {
                Map<String, Object> retourSurplus = new LinkedHashMap<>(base);
                retourSurplus.put("quantite", ligne.getSurplus());
                retourSurplus.put("motif", ligne.getSurplusMotif());
                retourSurplus.put("typeLigne", "SURPLUS_REFUSE");
                retours.add(retourSurplus);
                ligne.setRetourTrace(true);
            }
        }

        br.setStatut("VALIDE");
        br.setValidePar(auteur);
        br.setValideLe(LocalDateTime.now());
        brs.save(br);
        if (!entrees.isEmpty()) emettre("STOCK_ENTREE", "BR", br.getId(), entrees);
        if (!retours.isEmpty()) emettre("FOURNISSEUR_RETOUR", "BR", br.getId(), retours);
        if (!finances.isEmpty()) emettre("BLOC5_SURPLUS_ACCEPTE", "BR", br.getId(), finances);

        Map<Long, BigDecimal> cumulsApresValidation = cumulsBC(bc.getId());
        bc.setStatutReception(bc.getLignes().stream().allMatch(l -> reliquat(l, cumulsApresValidation).signum() == 0)
                ? "ENTIEREMENT_RECU"
                : bc.getLignes().stream().anyMatch(l -> reliquat(l, cumulsApresValidation).compareTo(l.getQuantite()) < 0)
                    ? "PARTIELLEMENT_RECU" : "NON_RECU");
        bcs.save(bc);
        return vueReception(br);
    }

    @Transactional
    public Map<String, Object> proposerAvenant(Long bcId, Avenant request, String auteur) {
        BonCommande bc = bcVerrouille(bcId);
        if (!"APPROUVE".equals(bc.getStatut())) throw ApiException.conflit("BC_NON_MODIFIABLE", "Seul un BC approuvé peut recevoir un avenant.");
        if (avenants.existsByBonCommandeIdAndStatut(bcId, "EN_ATTENTE_FINANCE")) {
            throw ApiException.conflit("AVENANT_EN_ATTENTE", "Un avenant attend déjà la décision de la Finance.");
        }
        if (request.delaiPaiement() != null && request.delaiPaiement() < 0) throw ApiException.badRequest("DELAI_INVALIDE", "Le délai de paiement doit être positif ou nul.");
        Set<Long> ids = new HashSet<>();
        Map<Long, BigDecimal> cumuls = cumulsBC(bcId);
        for (LigneAvenant ligne : request.lignes()) {
            LigneBonCommande actuelle = bc.getLignes().stream().filter(l -> l.getId().equals(ligne.ligneCommandeId())).findFirst()
                    .orElseThrow(() -> ApiException.badRequest("LIGNE_BC_INCONNUE", "L'avenant ne peut modifier que les lignes du BC."));
            if (!ids.add(ligne.ligneCommandeId())) throw ApiException.badRequest("LIGNE_DUPLIQUEE", "Une ligne de BC ne peut apparaître qu'une fois dans l'avenant.");
            if (ligne.quantite().compareTo(cumuls.getOrDefault(actuelle.getId(), BigDecimal.ZERO)) < 0) {
                throw ApiException.conflit("AVENANT_SOUS_QUANTITE_RECUE", "La quantité de l'avenant ne peut être inférieure aux quantités déjà acceptées.");
            }
        }
        if (ids.size() != bc.getLignes().size()) throw ApiException.badRequest("AVENANT_LIGNES_INCOMPLETES", "L'avenant doit reprendre toutes les lignes du BC.");

        AvenantBonCommande avenant = new AvenantBonCommande();
        avenant.setBonCommande(bc);
        avenant.setVersionCible(bc.getVersion() + 1);
        avenant.setMotif(request.motif().trim());
        avenant.setCreePar(auteur);
        try {
            avenant.setSnapshot(json.writeValueAsString(request));
        } catch (Exception e) {
            throw new IllegalStateException("Impossible d'enregistrer le snapshot d'avenant.", e);
        }
        return vueAvenant(avenants.save(avenant));
    }

    @Transactional
    public Map<String, Object> deciderAvenant(Long avenantId, DecisionAvenant decision, String auteur) {
        AvenantBonCommande avenant = avenants.findById(avenantId)
                .orElseThrow(() -> ApiException.notFound("Avenant introuvable."));
        if (!"EN_ATTENTE_FINANCE".equals(avenant.getStatut())) throw ApiException.conflit("AVENANT_DEJA_TRAITE", "Cet avenant a déjà été traité.");
        if (!Boolean.TRUE.equals(decision.budgetDisponible()) && blank(decision.motif())) {
            throw ApiException.badRequest("MOTIF_REQUIS", "Le refus d'un avenant exige un motif.");
        }
        avenant.setDecidePar(auteur);
        avenant.setDecideLe(LocalDateTime.now());
        avenant.setMotifDecision(decision.motif());
        if (!Boolean.TRUE.equals(decision.budgetDisponible())) {
            avenant.setStatut("REFUSE");
            return vueAvenant(avenants.save(avenant));
        }

        BonCommande bc = bcVerrouille(avenant.getBonCommande().getId());
        if (!"APPROUVE".equals(bc.getStatut())) throw ApiException.conflit("BC_NON_MODIFIABLE", "Le BC n'est plus dans un état permettant d'appliquer l'avenant.");
        Avenant request;
        try {
            request = json.readValue(avenant.getSnapshot(), Avenant.class);
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de relire le snapshot d'avenant.", e);
        }
        Map<Long, BigDecimal> cumuls = cumulsBC(bc.getId());
        for (LigneAvenant nouvelle : request.lignes()) {
            LigneBonCommande ligne = bc.getLignes().stream().filter(l -> l.getId().equals(nouvelle.ligneCommandeId())).findFirst().orElseThrow();
            BigDecimal recue = cumuls.getOrDefault(ligne.getId(), BigDecimal.ZERO);
            if (nouvelle.quantite().compareTo(recue) < 0) throw ApiException.conflit("AVENANT_SOUS_QUANTITE_RECUE", "L'avenant réduirait une quantité déjà réceptionnée.");
        }
        for (LigneAvenant nouvelle : request.lignes()) {
            LigneBonCommande ligne = bc.getLignes().stream().filter(l -> l.getId().equals(nouvelle.ligneCommandeId())).findFirst().orElseThrow();
            ligne.setQuantite(nouvelle.quantite());
            ligne.setPrixUnitaire(nouvelle.prixUnitaire());
        }
        if (request.dateLivraison() != null) bc.setDateLivraison(request.dateLivraison());
        if (request.delaiPaiement() != null) bc.setDelaiPaiement(request.delaiPaiement());
        bc.setTauxTva(request.tauxTva());
        if (request.conditions() != null) bc.setConditions(request.conditions());
        bc.setVersion(avenant.getVersionCible());
        bc.setBudgetDisponible(true);
        bc.setBudgetAuteur(auteur);
        bc.setBudgetDate(LocalDateTime.now());
        bc.setStatutReception(bc.getLignes().stream().allMatch(l -> reliquat(l, cumuls).signum() == 0)
                ? "ENTIEREMENT_RECU"
                : bc.getLignes().stream().anyMatch(l -> reliquat(l, cumuls).compareTo(l.getQuantite()) < 0)
                    ? "PARTIELLEMENT_RECU" : "NON_RECU");
        bcs.save(bc);
        avenant.setStatut("APPROUVE");
        return vueAvenant(avenants.save(avenant));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> evenements() {
        return events.findByStatutOrderById("A_TRANSMETTRE").stream().map(e -> Map.<String, Object>of(
                "id", e.getId(), "type", e.getType(), "referenceType", e.getReferenceType(),
                "referenceId", e.getReferenceId(), "payload", e.getPayload(), "statut", e.getStatut(), "creeLe", e.getCreeLe())).toList();
    }

    @Transactional
    public void acquitterEvenement(Long id) {
        EvenementBloc4 event = events.findById(id).orElseThrow(() -> ApiException.notFound("Événement d'intégration introuvable."));
        if (!"A_TRANSMETTRE".equals(event.getStatut())) throw ApiException.conflit("EVENEMENT_DEJA_TRAITE", "Cet événement a déjà été acquitté.");
        event.setStatut("TRANSMIS");
        events.save(event);
    }

    private Map<Long, BigDecimal> cumulsBC(Long bcId) {
        return brs.cumulsAcceptesBC(bcId).stream().collect(Collectors.toMap(
                CumulAccepteProjection::getLigneCommandeId, CumulAccepteProjection::getQuantiteAcceptee));
    }

    private Map<Long, Map<Long, BigDecimal>> cumulsTousBC() {
        return brs.cumulsAcceptesTousBC().stream().collect(Collectors.groupingBy(
                CumulAccepteProjection::getBonCommandeId,
                Collectors.toMap(CumulAccepteProjection::getLigneCommandeId, CumulAccepteProjection::getQuantiteAcceptee)));
    }

    private BigDecimal reliquat(LigneBonCommande ligne, Map<Long, BigDecimal> cumuls) {
        return ligne.getQuantite().subtract(cumul(ligne.getId(), cumuls)).max(BigDecimal.ZERO);
    }

    private BigDecimal cumul(Long ligneId, Map<Long, BigDecimal> cumuls) {
        return ligneId == null ? BigDecimal.ZERO : cumuls.getOrDefault(ligneId, BigDecimal.ZERO);
    }

    private void emettre(String type, String referenceType, Long referenceId, Object payload) {
        try {
            events.save(new EvenementBloc4(type, referenceType, referenceId, json.writeValueAsString(payload)));
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de créer l'événement d'intégration.", e);
        }
    }

    private BonCommande bc(Long id) {
        return bcs.findById(id).orElseThrow(() -> ApiException.notFound("Bon de commande introuvable."));
    }

    private BonCommande bcVerrouille(Long id) {
        return bcs.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("Bon de commande introuvable."));
    }

    private BonReception br(Long id) {
        return brs.findById(id).orElseThrow(() -> ApiException.notFound("Bon de réception introuvable."));
    }

    private void actif(BonCommande bc) {
        if ("ANNULE".equals(bc.getStatut())) throw ApiException.conflit("BC_ANNULE", "Le bon de commande est annulé.");
    }

    private BigDecimal nz(BigDecimal valeur) { return valeur == null ? BigDecimal.ZERO : valeur; }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private String nonBlank(String primary, String fallback) { return blank(primary) ? fallback : primary; }
    private BigDecimal montant(BigDecimal quantite, BigDecimal prix) { return quantite.multiply(prix).setScale(2, RoundingMode.HALF_UP); }
    private BigDecimal taxe(BigDecimal ht, BigDecimal taux) {
        return taux == null ? BigDecimal.ZERO : ht.multiply(taux).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    private Map<String, Object> payloadLigne(LigneBonReception ligne) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("produitRef", ligne.getLigneCommande().getProduitRef());
        map.put("ligneBCId", ligne.getLigneCommande().getId());
        map.put("ligneSourceRef", ligne.getLigneCommande().getSourceLigneRef());
        map.put("brLigneId", ligne.getId());
        map.put("brId", ligne.getBonReception().getId());
        return map;
    }

    private Map<String, Object> vue(BonCommande bc, Map<Long, BigDecimal> cumuls) {
        List<Map<String, Object>> lignes = bc.getLignes().stream().map(l -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", l.getId());
            map.put("sourceLigneRef", l.getSourceLigneRef());
            map.put("produitRef", l.getProduitRef());
            map.put("designation", l.getDesignation());
            map.put("quantite", l.getQuantite());
            map.put("prixUnitaire", l.getPrixUnitaire());
            map.put("unite", l.getUnite());
            map.put("montantHT", montant(l.getQuantite(), l.getPrixUnitaire()));
            map.put("quantiteAccepteeCumulee", cumul(l.getId(), cumuls));
            map.put("reliquat", reliquat(l, cumuls));
            return map;
        }).toList();
        List<BonReception> receptions = brs.findByBonCommandeId(bc.getId());
        BigDecimal montantSurplusHt = receptions.stream().filter(br -> "VALIDE".equals(br.getStatut()))
                .flatMap(br -> br.getLignes().stream())
                .filter(l -> "ACCEPTE".equals(l.getSurplusDecision()))
                .map(l -> montant(l.getSurplus(), l.getSurplusPrix()))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal montantSurplusTva = taxe(montantSurplusHt, bc.getTauxTva());
        BigDecimal montantSurplusTtc = montantSurplusHt.add(montantSurplusTva);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", bc.getId());
        result.put("numero", bc.getNumero());
        result.put("version", bc.getVersion());
        result.put("fournisseur", bc.getFournisseur());
        result.put("proformaRef", bc.getProformaRef());
        result.put("daRef", bc.getDaRef());
        result.put("statut", bc.getStatut());
        result.put("statutReception", bc.getStatutReception());
        result.put("dateLivraison", bc.getDateLivraison());
        result.put("delaiPaiement", bc.getDelaiPaiement());
        result.put("tauxTva", bc.getTauxTva());
        result.put("montantHT", bc.getMontantHT());
        result.put("montantTva", bc.getMontantTva());
        result.put("totalInitial", bc.getTotalInitial());
        result.put("montantSurplusAccepteHT", montantSurplusHt);
        result.put("montantTvaSurplus", montantSurplusTva);
        result.put("montantSurplusAccepte", montantSurplusTtc);
        result.put("totalAPayer", bc.getTotalInitial().add(montantSurplusTtc));
        result.put("conditions", bc.getConditions());
        result.put("budgetDisponible", bc.getBudgetDisponible());
        result.put("budgetAuteur", bc.getBudgetAuteur());
        result.put("budgetDate", bc.getBudgetDate());
        result.put("approuvePar", bc.getApprouvePar());
        result.put("approuveLe", bc.getApprouveLe());
        result.put("creePar", bc.getCreePar());
        result.put("creeLe", bc.getCreeLe());
        result.put("annulePar", bc.getAnnulePar());
        result.put("annuleLe", bc.getAnnuleLe());
        result.put("annuleMotif", bc.getAnnuleMotif());
        result.put("cloturePar", bc.getCloturePar());
        result.put("clotureLe", bc.getClotureLe());
        result.put("lignes", lignes);
        result.put("receptions", receptions.stream().map(this::vueReception).toList());
        result.put("avenants", avenants.findByBonCommandeIdOrderByVersionCible(bc.getId()).stream().map(this::vueAvenant).toList());
        return result;
    }

    private Map<String, Object> vueReception(BonReception br) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", br.getId());
        result.put("bcId", br.getBonCommande().getId());
        result.put("numeroBl", br.getNumeroBl());
        result.put("arriveeLe", br.getArriveeLe());
        result.put("receptionnaire", br.getReceptionnaire());
        result.put("observations", br.getObservations());
        result.put("statut", br.getStatut());
        result.put("creePar", br.getCreePar());
        result.put("creeLe", br.getCreeLe());
        result.put("validePar", br.getValidePar());
        result.put("valideLe", br.getValideLe());
        result.put("lignes", br.getLignes().stream().map(l -> {
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("id", l.getId());
            line.put("ligneCommandeId", l.getLigneCommande().getId());
            line.put("produitRef", l.getLigneCommande().getProduitRef());
            line.put("recue", l.getRecue());
            line.put("acceptee", l.getAcceptee());
            line.put("refusee", l.getRefusee());
            line.put("observations", l.getObservations());
            line.put("surplus", l.getSurplus());
            line.put("surplusDecision", l.getSurplusDecision() == null ? "EN_ATTENTE" : l.getSurplusDecision());
            line.put("surplusPrix", l.getSurplusPrix());
            line.put("surplusDelai", l.getSurplusDelai());
            line.put("surplusMontant", l.getSurplusPrix() == null ? BigDecimal.ZERO : montant(l.getSurplus(), l.getSurplusPrix()));
            line.put("decisionPar", l.getDecisionPar());
            line.put("decisionLe", l.getDecisionLe());
            line.put("surplusMotif", l.getSurplusMotif());
            line.put("retourTrace", l.isRetourTrace());
            return line;
        }).toList());
        return result;
    }

    private Map<String, Object> vueAvenant(AvenantBonCommande avenant) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", avenant.getId());
        result.put("bcId", avenant.getBonCommande().getId());
        result.put("versionCible", avenant.getVersionCible());
        result.put("motif", avenant.getMotif());
        result.put("statut", avenant.getStatut());
        result.put("creePar", avenant.getCreePar());
        result.put("creeLe", avenant.getCreeLe());
        result.put("decidePar", avenant.getDecidePar());
        result.put("decideLe", avenant.getDecideLe());
        result.put("motifDecision", avenant.getMotifDecision());
        result.put("snapshot", avenant.getSnapshot());
        return result;
    }
}
