package com.mrtovo.backend.achat.bloc4.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity @Table(name="b4_bon_commande") @Getter @Setter @NoArgsConstructor
public class BonCommande {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, unique=true) private String numero;
    @Column(nullable=false) private String fournisseur;
    @Column(name="proforma_ref", nullable=false) private String proformaRef;
    @Column(name="da_ref") private String daRef;
    @Column(name="proforma_valide", nullable=false) private boolean proformaValide;
    @Column(name="date_livraison") private LocalDate dateLivraison;
    @Column(name="delai_paiement") private Integer delaiPaiement;
    @Column(precision=16, scale=2) private BigDecimal taxes;
    @Column(columnDefinition="text") private String conditions;
    @Column(nullable=false) private String statut="EN_ATTENTE_BUDGET";
    @Column(name="statut_reception", nullable=false) private String statutReception="NON_RECU";
    @Column(name="budget_disponible") private Boolean budgetDisponible;
    @Column(name="budget_auteur") private String budgetAuteur;
    @Column(name="budget_date") private LocalDateTime budgetDate;
    @Column(name="approuve_par") private String approuvePar;
    @Column(name="approuve_le") private LocalDateTime approuveLe;
    @Column(name="cree_par", nullable=false) private String creePar;
    @Column(name="cree_le", nullable=false) private LocalDateTime creeLe=LocalDateTime.now();
    @Column(name="version_num", nullable=false) private int version=1;
    @OneToMany(mappedBy="bonCommande", cascade=CascadeType.ALL, orphanRemoval=true, fetch=FetchType.EAGER)
    private List<LigneBonCommande> lignes=new ArrayList<>();
    public BigDecimal getTotalInitial(){ return lignes.stream().map(l->l.getQuantite().multiply(l.getPrixUnitaire())).reduce(BigDecimal.ZERO, BigDecimal::add).add(taxes==null?BigDecimal.ZERO:taxes); }
}
