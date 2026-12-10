package com.mrtovo.backend.controller;

import com.mrtovo.backend.dto.AvoirRequest;
import com.mrtovo.backend.dto.BonReceptionDto;
import com.mrtovo.backend.dto.BonReceptionRequest;
import com.mrtovo.backend.dto.DecisionSurplusRequest;
import com.mrtovo.backend.dto.ExceptionFactureRequest;
import com.mrtovo.backend.dto.FactureDto;
import com.mrtovo.backend.dto.FactureRequest;
import com.mrtovo.backend.dto.FournisseurAchatRequest;
import com.mrtovo.backend.dto.FournisseurDto;
import com.mrtovo.backend.dto.PaiementDto;
import com.mrtovo.backend.dto.PaiementRequest;
import com.mrtovo.backend.dto.ProduitAchatRequest;
import com.mrtovo.backend.dto.ProduitDto;
import com.mrtovo.backend.service.AchatReferentielService;
import com.mrtovo.backend.service.BonReceptionService;
import com.mrtovo.backend.service.FactureService;
import com.mrtovo.backend.service.PaiementService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Module achat : receptions, factures fournisseur et paiements.
 * Les paiements et la validation des factures sont reserves a la finance et a la direction (SecurityConfig).
 */
@RestController
@RequestMapping("/api/achats")
public class AchatController {

    private final AchatReferentielService referentielService;
    private final BonReceptionService bonReceptionService;
    private final FactureService factureService;
    private final PaiementService paiementService;

    public AchatController(AchatReferentielService referentielService,
                           BonReceptionService bonReceptionService,
                           FactureService factureService,
                           PaiementService paiementService) {
        this.referentielService = referentielService;
        this.bonReceptionService = bonReceptionService;
        this.factureService = factureService;
        this.paiementService = paiementService;
    }

    // ------------------------------------------------------------------
    // Referentiels
    // ------------------------------------------------------------------

    @GetMapping("/produits")
    public List<ProduitDto> produits() {
        return referentielService.produits();
    }

    @PostMapping("/produits")
    @ResponseStatus(HttpStatus.CREATED)
    public ProduitDto creerProduit(@RequestBody ProduitAchatRequest request) {
        return referentielService.creerProduit(request);
    }

    @GetMapping("/fournisseurs")
    public List<FournisseurDto> fournisseurs() {
        return referentielService.fournisseurs();
    }

    @PostMapping("/fournisseurs")
    @ResponseStatus(HttpStatus.CREATED)
    public FournisseurDto creerFournisseur(@RequestBody FournisseurAchatRequest request) {
        return referentielService.creerFournisseur(request);
    }

    // ------------------------------------------------------------------
    // Bons de reception
    // ------------------------------------------------------------------

    @GetMapping("/bons-reception")
    public List<BonReceptionDto> bonsReception() {
        return bonReceptionService.lister();
    }

    @GetMapping("/bons-reception/{id}")
    public BonReceptionDto bonReception(@PathVariable Long id) {
        return bonReceptionService.detail(id);
    }

    @PostMapping("/bons-reception")
    @ResponseStatus(HttpStatus.CREATED)
    public BonReceptionDto creerBonReception(@RequestBody BonReceptionRequest request, Authentication auth) {
        return bonReceptionService.creer(request, auteur(auth));
    }

    @PostMapping("/bons-reception/{id}/valider")
    public BonReceptionDto validerBonReception(@PathVariable Long id, Authentication auth) {
        return bonReceptionService.valider(id, auteur(auth));
    }

    @PostMapping("/bons-reception/{id}/surplus")
    @PreAuthorize("hasRole('DIRECTION')")
    public BonReceptionDto deciderSurplus(@PathVariable Long id,
                                          @RequestBody DecisionSurplusRequest request,
                                          Authentication auth) {
        return bonReceptionService.deciderSurplus(id, request, auteur(auth));
    }

    // ------------------------------------------------------------------
    // Factures
    // ------------------------------------------------------------------

    @GetMapping("/factures")
    public List<FactureDto> factures() {
        return factureService.lister();
    }

    @GetMapping("/factures/{id}")
    public FactureDto facture(@PathVariable Long id) {
        return factureService.detail(id);
    }

    @PostMapping("/factures")
    @ResponseStatus(HttpStatus.CREATED)
    public FactureDto creerFacture(@RequestBody FactureRequest request, Authentication auth) {
        return factureService.creer(request, auteur(auth));
    }

    @PostMapping("/factures/{id}/controler")
    public FactureDto controlerFacture(@PathVariable Long id) {
        return factureService.controler(id);
    }

    @PostMapping("/factures/{id}/valider")
    @PreAuthorize("hasAnyRole('FINANCE','DIRECTION')")
    public FactureDto validerFacture(@PathVariable Long id, Authentication auth) {
        return factureService.valider(id, auteur(auth));
    }

    @PostMapping("/factures/{id}/exception")
    @PreAuthorize("hasAnyRole('FINANCE','DIRECTION')")
    public FactureDto exceptionFacture(@PathVariable Long id,
                                       @RequestBody ExceptionFactureRequest request,
                                       Authentication auth) {
        return factureService.exception(id, request, auteur(auth));
    }

    @PostMapping("/factures/{id}/avoir")
    @PreAuthorize("hasAnyRole('FINANCE','DIRECTION')")
    public FactureDto avoir(@PathVariable Long id, @RequestBody AvoirRequest request, Authentication auth) {
        return factureService.avoir(id, request, auteur(auth));
    }

    // ------------------------------------------------------------------
    // Paiements
    // ------------------------------------------------------------------

    @GetMapping("/paiements")
    @PreAuthorize("hasAnyRole('FINANCE','DIRECTION')")
    public List<PaiementDto> paiements() {
        return paiementService.lister();
    }

    @PostMapping("/paiements")
    @PreAuthorize("hasAnyRole('FINANCE','DIRECTION')")
    @ResponseStatus(HttpStatus.CREATED)
    public PaiementDto enregistrerPaiement(@RequestBody PaiementRequest request, Authentication auth) {
        return paiementService.enregistrer(request, auteur(auth));
    }

    private String auteur(Authentication auth) {
        return auth == null ? "systeme" : auth.getName();
    }
}
