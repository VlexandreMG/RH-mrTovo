package com.mrtovo.backend.dto;

import java.math.BigDecimal;

public record AffectationPaiementRequest(Long factureId, BigDecimal montant) {
}
