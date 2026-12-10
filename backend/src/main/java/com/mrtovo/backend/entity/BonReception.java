package com.mrtovo.backend.entity;

import jakarta.persistence.CascadeType;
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

/** Reception fournisseur : quantites recues, acceptees, refusees et surplus eventuel. */
@Entity
@Table(name = "bon_reception", schema = "mrtovo")
@Getter
@Setter
@NoArgsConstructor
public class BonReception {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String numero;

    @Column(name = "date_reception", nullable = false)
    private LocalDate dateReception;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_fournisseur", nullable = false)
    private Fournisseur fournisseur;

    /** Commande d'origine (proxy du BC dans le module achat actuel), facultative. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_demande_achat")
    private DemandeAchat demandeAchat;

    @Column(name = "reference_commande", length = 80)
    private String referenceCommande;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutBonReception statut = StatutBonReception.EN_ATTENTE;

    /** Delai de paiement du pro-forma retenu, applique aux lignes normales. */
    @Column(name = "delai_paiement_jours", nullable = false)
    private Integer delaiPaiementJours = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_surplus", nullable = false, length = 20)
    private StatutSurplus statutSurplus = StatutSurplus.NON_CONCERNE;

    /** Delai de paiement propre au surplus, saisi sur le bon de reception. */
    @Column(name = "delai_paiement_surplus_jours")
    private Integer delaiPaiementSurplusJours;

    @Column(name = "motif_surplus", length = 255)
    private String motifSurplus;

    @Column(name = "surplus_decide_par", length = 150)
    private String surplusDecidePar;

    @Column(name = "surplus_decide_le")
    private OffsetDateTime surplusDecideLe;

    @Column(name = "stock_applique", nullable = false)
    private boolean stockApplique = false;

    @Column(name = "cree_par", length = 150)
    private String creePar;

    @CreationTimestamp
    @Column(name = "date_creation", nullable = false)
    private OffsetDateTime dateCreation;

    @OneToMany(mappedBy = "bonReception", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<LigneBonReception> lignes = new ArrayList<>();

    public void addLigne(LigneBonReception ligne) {
        ligne.setBonReception(this);
        this.lignes.add(ligne);
    }

    public BigDecimal totalAccepteHT() {
        return lignes.stream()
                .map(LigneBonReception::montantAccepteHT)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalSurplusHT() {
        return lignes.stream()
                .map(LigneBonReception::montantSurplusHT)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public boolean aUnSurplus() {
        return lignes.stream().anyMatch(l -> l.getSurplusRecu() != null && l.getSurplusRecu().signum() > 0);
    }
}
