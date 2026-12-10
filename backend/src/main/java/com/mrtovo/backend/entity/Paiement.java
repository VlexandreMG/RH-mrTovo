package com.mrtovo.backend.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Paiement unique, reparti sur une ou plusieurs factures (FA-04). */
@Entity
@Table(name = "paiement", schema = "mrtovo")
@Getter
@Setter
@NoArgsConstructor
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String reference;

    @Column(name = "date_paiement", nullable = false)
    private LocalDate datePaiement;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal montant = BigDecimal.ZERO;

    @Column(name = "mode_paiement", length = 50)
    private String modePaiement;

    @Column(name = "auteur", length = 150)
    private String auteur;

    @CreationTimestamp
    @Column(name = "date_creation", nullable = false)
    private OffsetDateTime dateCreation;

    @OneToMany(mappedBy = "paiement", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<AffectationPaiement> affectations = new ArrayList<>();

    public void addAffectation(AffectationPaiement affectation) {
        affectation.setPaiement(this);
        this.affectations.add(affectation);
    }
}
