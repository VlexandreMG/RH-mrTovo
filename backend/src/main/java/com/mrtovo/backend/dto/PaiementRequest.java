package com.mrtovo.backend.dto;

import java.time.LocalDate;
import java.util.List;

public record PaiementRequest(
        String reference,
        LocalDate datePaiement,
        String modePaiement,
        List<AffectationPaiementRequest> affectations) {
}
