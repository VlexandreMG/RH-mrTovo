package com.mrtovo.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record PaiementDto(
        Long id,
        String reference,
        LocalDate datePaiement,
        BigDecimal montant,
        String modePaiement,
        String auteur,
        OffsetDateTime dateCreation,
        List<AffectationPaiementDto> affectations) {
}
