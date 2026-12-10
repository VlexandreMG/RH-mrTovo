package com.mrtovo.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import java.time.LocalDate;

/** Ligne facturee : produit commande ou surplus accepte, avec son prix et son echeance. */
@Entity
@Table(name = "facture_ligne", schema = "mrtovo")
@Getter
@Setter
@NoArgsConstructor
public class LigneFacture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_facture", nullable = false)
    private Facture facture;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_produit", nullable = false)
    private Produit produit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeLigneFacture type = TypeLigneFacture.NORMALE;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantite = BigDecimal.ZERO;

    @Column(name = "prix_unitaire", nullable = false, precision = 15, scale = 2)
    private BigDecimal prixUnitaire = BigDecimal.ZERO;

    @Column(name = "montant_ht", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantHT = BigDecimal.ZERO;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;

    /** Ligne du bon de reception dont cette ligne decoule (traçabilite du rapprochement). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_ligne_bon_reception")
    private LigneBonReception ligneBonReception;
}
