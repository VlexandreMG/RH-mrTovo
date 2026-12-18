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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * L'offre d'un fournisseur pour une consultation.
 * Les totaux ne sont pas stockés : ils sont calculés à partir des champs.
 */
@Entity
@Table(name = "proforma")
@Getter
@Setter
@NoArgsConstructor
public class Proforma {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_fournisseur", nullable = false)
    private Fournisseur fournisseur;

    // Plus tard, quand la classe Consultation existera :
    // @ManyToOne(fetch = FetchType.LAZY, optional = false)
    // @JoinColumn(name = "id_consultation", nullable = false)
    // private Consultation consultation;

    /** Quantité proposée par le fournisseur (elle peut différer de la quantité demandée). */
    @Column(nullable = false)
    private int quantite;

    @Column(name = "prix_unitaire", nullable = false, precision = 15, scale = 2)
    private BigDecimal prixUnitaire;

    /** En pourcentage : 20.00 pour 20 %. */
    @Column(name = "taux_tva", nullable = false, precision = 5, scale = 2)
    private BigDecimal tauxTva = BigDecimal.ZERO;

    @Column(name = "date_livraison", nullable = false)
    private LocalDate dateLivraison;

    @Column(name = "date_validite", nullable = false)
    private LocalDate dateValidite;

    /** En jours. */
    @Column(name = "delai_paiement", nullable = false)
    private int delaiPaiement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutProforma statut = StatutProforma.EN_ATTENTE;

    /** Transport, installation… Aucune colonne en plus : la liaison est décrite dans FraisProforma. */
    @OneToMany(mappedBy = "proforma", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FraisProforma> frais = new ArrayList<>();

    /** Ajoute un frais en remplissant les deux côtés de la liaison. */
    public void ajouterFrais(String libelle, BigDecimal montant) {
        FraisProforma ligne = new FraisProforma();
        ligne.setProforma(this);
        ligne.setLibelle(libelle);
        ligne.setMontant(montant);
        frais.add(ligne);
    }

    // ------------------------------------------------------------ Totaux calculés

    /** Quantité × prix unitaire. */
    public BigDecimal getMontantMarchandise() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }

    public BigDecimal getTotalFrais() {
        return frais.stream()
                .map(FraisProforma::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Marchandise + frais, hors taxes. */
    public BigDecimal getTotalHt() {
        return getMontantMarchandise().add(getTotalFrais());
    }

    public BigDecimal getMontantTva() {
        return getTotalHt().multiply(tauxTva).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    public BigDecimal getTotalTtc() {
        return getTotalHt().add(getMontantTva());
    }

    /** Règle PF-08 : une offre expirée ne peut pas être retenue. */
    public boolean estExpire(LocalDate aujourdhui) {
        return dateValidite.isBefore(aujourdhui);
    }
}