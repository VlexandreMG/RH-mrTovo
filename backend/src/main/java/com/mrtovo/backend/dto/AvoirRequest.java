package com.mrtovo.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AvoirRequest(
        String numero,
        LocalDate dateAvoir,
        BigDecimal montant,
        String motif) {
}
