package com.mrtovo.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/** Reglages du module achat, modifiables dans application.properties (FA-16). */
@ConfigurationProperties(prefix = "achat")
public class AchatProperties {

    /** Tolerance sur l'ecart de prix, en pourcentage du prix commande. */
    private BigDecimal tolerancePrixPourcent = BigDecimal.ZERO;

    /** Tolerance sur l'ecart de quantite, en pourcentage de la quantite acceptee. */
    private BigDecimal toleranceQuantitePourcent = BigDecimal.ZERO;

    public BigDecimal getTolerancePrixPourcent() {
        return tolerancePrixPourcent;
    }

    public void setTolerancePrixPourcent(BigDecimal tolerancePrixPourcent) {
        this.tolerancePrixPourcent = tolerancePrixPourcent;
    }

    public BigDecimal getToleranceQuantitePourcent() {
        return toleranceQuantitePourcent;
    }

    public void setToleranceQuantitePourcent(BigDecimal toleranceQuantitePourcent) {
        this.toleranceQuantitePourcent = toleranceQuantitePourcent;
    }
}
