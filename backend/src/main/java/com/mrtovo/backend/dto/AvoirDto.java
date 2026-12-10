package com.mrtovo.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record AvoirDto(
        Long id,
        String numero,
        LocalDate dateAvoir,
        BigDecimal montant,
        String motif,
        String auteur,
        OffsetDateTime dateCreation) {
}
