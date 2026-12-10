package com.mrtovo.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Produit d'un bon de reception, avec la part acceptee, refusee et le surplus. */
@Entity
@Table(name = "bon_reception_ligne", schema = "mrtovo")
@Getter
@Setter
@NoArgsConstructor
public class LigneBonReception {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_bon_reception", nullable = false)
    private BonReception bonReception;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_produit", nullable = false)
    private Produit produit;

    @Column(name = "quantite_commandee", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantiteCommandee = BigDecimal.ZERO;

    @Column(name = "quantite_recue", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantiteRecue = BigDecimal.ZERO;

    @Column(name = "quantite_acceptee", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantiteAcceptee = BigDecimal.ZERO;

    @Column(name = "quantite_refusee", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantiteRefusee = BigDecimal.ZERO;

    /** Quantite recue au-dela de la quantite commandee. */
    @Column(name = "surplus_recu", nullable = false, precision = 12, scale = 2)
    private BigDecimal surplusRecu = BigDecimal.ZERO;

    @Column(name = "surplus_accepte", nullable = false, precision = 12, scale = 2)
    private BigDecimal surplusAccepte = BigDecimal.ZERO;

    /** Prix unitaire commande (BC / pro-forma). */
    @Column(name = "prix_unitaire", nullable = false, precision = 15, scale = 2)
    private BigDecimal prixUnitaire = BigDecimal.ZERO;

    /** Prix unitaire du surplus, negocie sur le bon de reception. */
    @Column(name = "prix_surplus_unitaire", precision = 15, scale = 2)
    private BigDecimal prixSurplusUnitaire;

    public BigDecimal montantAccepteHT() {
        return quantiteAcceptee.multiply(prixUnitaire);
    }

    public BigDecimal montantSurplusHT() {
        if (surplusAccepte == null || surplusAccepte.signum() == 0 || prixSurplusUnitaire == null) {
            return BigDecimal.ZERO;
        }
        return surplusAccepte.multiply(prixSurplusUnitaire);
    }

    public boolean aUnSurplus() {
        return surplusRecu != null && surplusRecu.signum() > 0;
    }
}
