package com.mrtovo.backend.achat.bloc4.entity;
import jakarta.persistence.*; import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter; import java.time.LocalDateTime; import java.util.ArrayList; import java.util.List;
@Entity @Table(name="b4_bon_reception") @Getter @Setter @NoArgsConstructor
public class BonReception {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="bc_id",nullable=false) private BonCommande bonCommande;
 @Column(name="numero_bl") private String numeroBl;
 @Column(name="arrivee_le",nullable=false) private LocalDateTime arriveeLe;
 @Column(nullable=false) private String receptionnaire;
 @Column(columnDefinition="text") private String observations;
 @Column(nullable=false) private String statut="BROUILLON";
 @Column(name="cree_par") private String creePar;
 @Column(name="cree_le",nullable=false) private LocalDateTime creeLe=LocalDateTime.now();
 @Column(name="valide_par") private String validePar;
 @Column(name="valide_le") private LocalDateTime valideLe;
 @OneToMany(mappedBy="bonReception",cascade=CascadeType.ALL,orphanRemoval=true,fetch=FetchType.EAGER) private List<LigneBonReception> lignes=new ArrayList<>();
}
