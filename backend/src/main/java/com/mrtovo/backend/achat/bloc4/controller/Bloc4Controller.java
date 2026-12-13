package com.mrtovo.backend.achat.bloc4.controller;

import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.*;
import com.mrtovo.backend.achat.bloc4.service.Bloc4Service;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bloc4")
public class Bloc4Controller {
    private final Bloc4Service service;

    public Bloc4Controller(Bloc4Service service) { this.service = service; }

    @GetMapping("/proformas-validees")
    @PreAuthorize("hasRole('RH')")
    public List<?> proformasValidees() { return service.proformasValidees(); }

    @GetMapping("/bons-commande")
    @PreAuthorize("hasAnyRole('RH','FINANCE','DIRECTION')")
    public List<Map<String, Object>> lister() { return service.lister(); }

    @GetMapping("/bons-commande/{id}")
    @PreAuthorize("hasAnyRole('RH','FINANCE','DIRECTION')")
    public Map<String, Object> detail(@PathVariable Long id) { return service.detail(id); }

    @PostMapping("/bons-commande")
    @PreAuthorize("hasRole('RH')")
    public Map<String, Object> creer(@Valid @RequestBody CreerBonCommande request, Authentication auth) {
        return service.creer(request, auth.getName());
    }

    @PostMapping("/bons-commande/{id}/budget")
    @PreAuthorize("hasRole('FINANCE')")
    public Map<String, Object> budget(@PathVariable Long id, @Valid @RequestBody Budget request, Authentication auth) {
        return service.budget(id, request, auth.getName());
    }

    @PostMapping("/bons-commande/{id}/approuver")
    @PreAuthorize("hasRole('RH')")
    public Map<String, Object> approuver(@PathVariable Long id, Authentication auth) {
        return service.approuver(id, auth.getName());
    }

    @PostMapping("/bons-commande/{id}/annuler")
    @PreAuthorize("hasRole('RH')")
    public Map<String, Object> annuler(@PathVariable Long id, @Valid @RequestBody Annulation request, Authentication auth) {
        return service.annuler(id, auth.getName(), request.motif());
    }

    @PostMapping("/bons-commande/{id}/cloturer")
    @PreAuthorize("hasAnyRole('RH','FINANCE')")
    public Map<String, Object> cloturer(@PathVariable Long id, Authentication auth) {
        return service.cloturer(id, auth.getName());
    }

    @PostMapping("/bons-commande/{id}/receptions")
    @PreAuthorize("hasRole('RH')")
    public Map<String, Object> reception(@PathVariable Long id, @Valid @RequestBody Reception request, Authentication auth) {
        return service.creerReception(id, request, auth.getName());
    }

    @PostMapping("/receptions/{brId}/lignes/{ligneId}/decision-surplus")
    @PreAuthorize("hasRole('DIRECTION')")
    public Map<String, Object> surplus(@PathVariable Long brId, @PathVariable Long ligneId,
            @Valid @RequestBody DecisionSurplus request, Authentication auth) {
        return service.decider(brId, ligneId, request, auth.getName());
    }

    @PostMapping("/receptions/{id}/valider")
    @PreAuthorize("hasRole('RH')")
    public Map<String, Object> valider(@PathVariable Long id, Authentication auth) {
        return service.valider(id, auth.getName());
    }

    @PostMapping("/bons-commande/{id}/avenants")
    @PreAuthorize("hasRole('RH')")
    public Map<String, Object> proposerAvenant(@PathVariable Long id, @Valid @RequestBody Avenant request, Authentication auth) {
        return service.proposerAvenant(id, request, auth.getName());
    }

    @PostMapping("/avenants/{id}/decision-budget")
    @PreAuthorize("hasRole('FINANCE')")
    public Map<String, Object> deciderAvenant(@PathVariable Long id, @Valid @RequestBody DecisionAvenant request, Authentication auth) {
        return service.deciderAvenant(id, request, auth.getName());
    }

    @GetMapping("/evenements-integration")
    @PreAuthorize("hasAnyRole('RH','FINANCE','DIRECTION')")
    public List<Map<String, Object>> events() { return service.evenements(); }

    @PostMapping("/evenements-integration/{id}/acquitter")
    @PreAuthorize("hasRole('RH')")
    public void acquitter(@PathVariable Long id) { service.acquitterEvenement(id); }
}
