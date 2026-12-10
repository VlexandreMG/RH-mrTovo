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

/** Facture fournisseur rattachee a un bon de reception valide. */
@Entity
@Table(name = "facture", schema = "mrtovo")
@Getter
@Setter
@NoArgsConstructor
public class Facture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Numero de la facture chez le fournisseur : unique (FA-10). */
    @Column(name = "numero_fournisseur", nullable = false, unique = true, length = 80)
    private String numeroFournisseur;

    @Column(name = "date_facture", nullable = false)
    private LocalDate dateFacture;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_bon_reception", nullable = false)
    private BonReception bonReception;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_fournisseur", nullable = false)
    private Fournisseur fournisseur;

    @Column(name = "reference_bc", length = 80)
    private String referenceBC;

    /** Taux de TVA en pourcentage, conserve tel qu'a la date de la facture. */
    @Column(name = "taux_tva", nullable = false, precision = 6, scale = 2)
    private BigDecimal tauxTVA = BigDecimal.ZERO;

    @Column(name = "montant_ht", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantHT = BigDecimal.ZERO;

    @Column(name = "montant_tva", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantTVA = BigDecimal.ZERO;

    @Column(name = "montant_ttc", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantTTC = BigDecimal.ZERO;

    @Column(name = "montant_paye", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantPaye = BigDecimal.ZERO;

    @Column(name = "montant_avoir", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantAvoir = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_validation", nullable = false, length = 20)
    private StatutValidationFacture statutValidation = StatutValidationFacture.A_CONTROLER;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_reglement", nullable = false, length = 30)
    private StatutReglementFacture statutReglement = StatutReglementFacture.A_PAYER;

    @Column(name = "date_echeance_normale")
    private LocalDate dateEcheanceNormale;

    @Column(name = "date_echeance_surplus")
    private LocalDate dateEcheanceSurplus;

    @Column(name = "motif_blocage", length = 500)
    private String motifBlocage;

    @Column(name = "cree_par", length = 150)
    private String creePar;

    @CreationTimestamp
    @Column(name = "date_creation", nullable = false)
    private OffsetDateTime dateCreation;

    @OneToMany(mappedBy = "facture", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<LigneFacture> lignes = new ArrayList<>();

    @OneToMany(mappedBy = "facture", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Avoir> avoirs = new ArrayList<>();

    public void addLigne(LigneFacture ligne) {
        ligne.setFacture(this);
        this.lignes.add(ligne);
    }

    public BigDecimal montantDu() {
        BigDecimal avoir = montantAvoir == null ? BigDecimal.ZERO : montantAvoir;
        BigDecimal paye = montantPaye == null ? BigDecimal.ZERO : montantPaye;
        return montantTTC.subtract(avoir).subtract(paye).max(BigDecimal.ZERO);
    }

    /** Met a jour le statut de reglement apres un paiement ou un avoir (FA-11, FA-12). */
    public void recalculerReglement() {
        BigDecimal avoir = montantAvoir == null ? BigDecimal.ZERO : montantAvoir;
        BigDecimal paye = montantPaye == null ? BigDecimal.ZERO : montantPaye;
        BigDecimal reduit = avoir.add(paye);
        if (montantTTC != null && reduit.compareTo(montantTTC) >= 0) {
            statutReglement = StatutReglementFacture.SOLDEE;
        } else if (reduit.signum() > 0) {
            statutReglement = StatutReglementFacture.PARTIELLEMENT_PAYEE;
        } else {
            statutReglement = StatutReglementFacture.A_PAYER;
        }
    }
}
