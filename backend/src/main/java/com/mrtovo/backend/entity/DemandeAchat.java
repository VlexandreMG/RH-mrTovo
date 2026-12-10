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

@Entity
@Table(name = "demandeachat", schema = "mrtovo")
@Getter
@Setter
@NoArgsConstructor
public class DemandeAchat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "idtypedemandeachat", nullable = false)
    private TypeDemandeAchat typeDemandeAchat;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "idproduit", nullable = false)
    private Produit produit;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantite;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "idunite")
    private Unite unite;

    @Column(name = "totalestimatif", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalEstimatif;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "iddepartement", nullable = false)
    private Departement departement;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "idutilisateur", nullable = false)
    private Utilisateur utilisateur;

    @CreationTimestamp
    @Column(name = "dateetheuredemande", nullable = false)
    private OffsetDateTime dateEtHeureDemande;

    @Column(name = "datebesoin", nullable = false)
    private LocalDate dateBesoin;

    @Column(nullable = false, length = 50)
    private String motif;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "idstatutdemande", nullable = false)
    private StatutDemandeAchat statutDemandeAchat;
}
