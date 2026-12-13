package com.mrtovo.backend.achat.bloc4.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Bloc4Requests {
    private Bloc4Requests() {}

    /** Internal, trusted snapshot returned only by ProformaValideePort. */
    public record ProformaValide(
            String fournisseur, String proformaRef, String daRef, boolean validee,
            LocalDate dateLivraison, Integer delaiPaiement, BigDecimal tauxTva,
            BigDecimal taxes, String conditions, List<LigneProforma> lignes) {}

    /** Public creation request: callers identify a source; they cannot supply commercial terms. */
    public record CreerBonCommande(@NotBlank String proformaRef) {}

    public record LigneProforma(String ligneRef, String produitRef, String designation,
            BigDecimal quantite, BigDecimal prixUnitaire, String unite) {}

    public record Budget(@NotNull Boolean disponible, String commentaire) {}

    public record Annulation(@NotBlank String motif) {}

    public record LigneReception(@NotNull Long ligneCommandeId,
            @NotNull @DecimalMin("0.000") BigDecimal recue,
            @NotNull @DecimalMin("0.000") BigDecimal acceptee,
            @NotNull @DecimalMin("0.000") BigDecimal refusee,
            BigDecimal surplus, BigDecimal surplusPrix, Integer surplusDelai, String observations) {}

    /** The receiver is always derived from the authenticated principal, not from this payload. */
    public record Reception(String numeroBl, String observations,
            @NotEmpty List<@Valid LigneReception> lignes) {}

    public record DecisionSurplus(@NotNull Boolean accepter, String motif) {}

    public record LigneAvenant(@NotNull Long ligneCommandeId,
            @NotNull @DecimalMin(value="0.001") BigDecimal quantite,
            @NotNull @DecimalMin("0.00") BigDecimal prixUnitaire) {}

    /** Full replacement snapshot for editable BC terms; source/product references remain immutable. */
    public record Avenant(@NotBlank String motif, LocalDate dateLivraison,
            Integer delaiPaiement, @NotNull @DecimalMin("0.00") BigDecimal tauxTva,
            String conditions, @NotEmpty List<@Valid LigneAvenant> lignes) {}

    public record DecisionAvenant(@NotNull Boolean budgetDisponible, String motif) {}
}
