package com.mrtovo.backend.dto;

import java.math.BigDecimal;

public record AffectationPaiementDto(
        Long factureId,
        String numeroFournisseur,
        BigDecimal montant) {
}
