package com.mrtovo.backend.dto;

import java.math.BigDecimal;

public record LigneFactureRequest(
        Long produitId,
        String type,
        BigDecimal quantite,
        BigDecimal prixUnitaire) {
}
