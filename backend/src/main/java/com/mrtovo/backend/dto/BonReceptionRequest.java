package com.mrtovo.backend.dto;

import java.time.LocalDate;
import java.util.List;

public record BonReceptionRequest(
        String numero,
        LocalDate dateReception,
        Long fournisseurId,
        Long demandeAchatId,
        String referenceCommande,
        Integer delaiPaiementJours,
        Integer delaiPaiementSurplusJours,
        List<LigneBonReceptionRequest> lignes) {
}
