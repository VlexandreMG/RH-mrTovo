package com.mrtovo.backend.dto;

import java.math.BigDecimal;

public record LigneBonReceptionDto(
        Long id,
        Long produitId,
        String produit,
        BigDecimal quantiteCommandee,
        BigDecimal quantiteRecue,
        BigDecimal quantiteAcceptee,
        BigDecimal quantiteRefusee,
        BigDecimal surplusRecu,
        BigDecimal surplusAccepte,
        BigDecimal prixUnitaire,
        BigDecimal prixSurplusUnitaire,
        BigDecimal montantAccepteHT,
        BigDecimal montantSurplusHT,
        BigDecimal quantiteDejaFacturee,
        BigDecimal surplusDejaFacture) {
}
