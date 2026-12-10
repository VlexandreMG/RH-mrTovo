package com.mrtovo.backend.dto;

import java.math.BigDecimal;

public record LigneBonReceptionRequest(
        Long produitId,
        BigDecimal quantiteCommandee,
        BigDecimal quantiteRecue,
        BigDecimal quantiteAcceptee,
        BigDecimal prixUnitaire,
        BigDecimal prixSurplusUnitaire) {
}
