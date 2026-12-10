package com.mrtovo.backend.dto;

import java.math.BigDecimal;

public record ParametreAcceptationDto(
        Long id,
        Long idDepartement,
        BigDecimal montantMax,
        String role) {
}
