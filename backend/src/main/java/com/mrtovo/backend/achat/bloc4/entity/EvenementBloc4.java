package com.mrtovo.backend.achat.bloc4.entity;
import jakarta.persistence.*; import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter; import java.time.LocalDateTime;
@Entity @Table(name="b4_evenement_outbox") @Getter @Setter @NoArgsConstructor
public class EvenementBloc4 {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private String type;
 @Column(name="reference_type",nullable=false) private String referenceType;
 @Column(name="reference_id",nullable=false) private Long referenceId;
 @Column(nullable=false,columnDefinition="text") private String payload;
 @Column(nullable=false) private String statut="A_TRANSMETTRE";
 @Column(name="cree_le",nullable=false) private LocalDateTime creeLe=LocalDateTime.now();
 public EvenementBloc4(String type,String referenceType,Long referenceId,String payload){this.type=type;this.referenceType=referenceType;this.referenceId=referenceId;this.payload=payload;}
}
