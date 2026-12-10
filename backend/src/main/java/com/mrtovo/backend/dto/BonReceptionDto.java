package com.mrtovo.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record BonReceptionDto(
        Long id,
        String numero,
        LocalDate dateReception,
        Long fournisseurId,
        String fournisseur,
        Long demandeAchatId,
        String referenceCommande,
        String statut,
        String statutSurplus,
        Integer delaiPaiementJours,
        Integer delaiPaiementSurplusJours,
        String motifSurplus,
        String surplusDecidePar,
        OffsetDateTime surplusDecideLe,
        boolean stockApplique,
        String creePar,
        OffsetDateTime dateCreation,
        BigDecimal totalAccepteHT,
        BigDecimal totalSurplusHT,
        BigDecimal montantFactureTTC,
        BigDecimal montantPaye,
        BigDecimal resteAPayer,
        List<LigneBonReceptionDto> lignes) {
}
