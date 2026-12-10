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
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Avoir fournisseur : vient en deduction du montant du (FA-13). */
@Entity
@Table(name = "avoir", schema = "mrtovo")
@Getter
@Setter
@NoArgsConstructor
public class Avoir {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_facture", nullable = false)
    private Facture facture;

    @Column(length = 80)
    private String numero;

    @Column(name = "date_avoir", nullable = false)
    private LocalDate dateAvoir;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal montant = BigDecimal.ZERO;

    @Column(length = 500)
    private String motif;

    @Column(name = "auteur", length = 150)
    private String auteur;

    @CreationTimestamp
    @Column(name = "date_creation", nullable = false)
    private OffsetDateTime dateCreation;
}
