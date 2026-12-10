package com.mrtovo.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record FactureDto(
        Long id,
        String numeroFournisseur,
        LocalDate dateFacture,
        Long bonReceptionId,
        String numeroBonReception,
        Long fournisseurId,
        String fournisseur,
        String referenceBC,
        BigDecimal tauxTVA,
        BigDecimal montantHT,
        BigDecimal montantTVA,
        BigDecimal montantTTC,
        BigDecimal montantPaye,
        BigDecimal montantAvoir,
        BigDecimal montantDu,
        String statutValidation,
        String statutReglement,
        LocalDate dateEcheanceNormale,
        LocalDate dateEcheanceSurplus,
        String motifBlocage,
        String creePar,
        OffsetDateTime dateCreation,
        List<LigneFactureDto> lignes,
        List<AvoirDto> avoirs) {
}
