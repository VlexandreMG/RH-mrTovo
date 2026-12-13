package com.mrtovo.backend.achat.bloc4.entity;
import jakarta.persistence.*; import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter; import java.math.BigDecimal; import java.time.LocalDateTime;
@Entity @Table(name="b4_ligne_br") @Getter @Setter @NoArgsConstructor
public class LigneBonReception {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="br_id",nullable=false) private BonReception bonReception;
 @ManyToOne(fetch=FetchType.EAGER) @JoinColumn(name="ligne_bc_id",nullable=false) private LigneBonCommande ligneCommande;
 @Column(nullable=false,precision=16,scale=3) private BigDecimal recue;
 @Column(nullable=false,precision=16,scale=3) private BigDecimal acceptee;
 @Column(nullable=false,precision=16,scale=3) private BigDecimal refusee;
 @Column(columnDefinition="text") private String observations;
 @Column(name="surplus_quantite",nullable=false,precision=16,scale=3) private BigDecimal surplus=BigDecimal.ZERO;
 @Column(name="surplus_prix",precision=16,scale=2) private BigDecimal surplusPrix;
 @Column(name="surplus_delai") private Integer surplusDelai;
 @Column(name="surplus_decision") private String surplusDecision;
 @Column(name="surplus_motif") private String surplusMotif;
 @Column(name="decision_par") private String decisionPar;
 @Column(name="decision_le") private LocalDateTime decisionLe;
 @Column(name="retour_trace",nullable=false) private boolean retourTrace;
}
