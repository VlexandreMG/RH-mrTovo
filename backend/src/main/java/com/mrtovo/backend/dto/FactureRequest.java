package com.mrtovo.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record FactureRequest(
        String numeroFournisseur,
        LocalDate dateFacture,
        Long bonReceptionId,
        String referenceBC,
        BigDecimal tauxTVA,
        List<LigneFactureRequest> lignes) {
}
