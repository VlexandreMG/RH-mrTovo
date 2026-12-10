package com.mrtovo.backend.achat.bloc4.entity;
import jakarta.persistence.*; import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter; import java.math.BigDecimal;
@Entity @Table(name="b4_ligne_bc") @Getter @Setter @NoArgsConstructor
public class LigneBonCommande {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="bc_id",nullable=false) private BonCommande bonCommande;
 @Column(name="source_ligne_ref",nullable=false) private String sourceLigneRef;
 @Column(name="produit_ref",nullable=false) private String produitRef;
 @Column(nullable=false) private String designation;
 @Column(nullable=false,precision=16,scale=3) private BigDecimal quantite;
 @Column(name="prix_unitaire",nullable=false,precision=16,scale=2) private BigDecimal prixUnitaire;
 @Column(name="unite") private String unite;
}
