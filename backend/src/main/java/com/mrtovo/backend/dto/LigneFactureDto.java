package com.mrtovo.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LigneFactureDto(
        Long id,
        Long produitId,
        String produit,
        String type,
        BigDecimal quantite,
        BigDecimal prixUnitaire,
        BigDecimal montantHT,
        LocalDate dateEcheance) {
}
