package com.mrtovo.backend.achat.bloc4.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "b4_avenant_bc")
@Getter @Setter @NoArgsConstructor
public class AvenantBonCommande {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bc_id", nullable = false)
    private BonCommande bonCommande;

    @Column(name = "version_cible", nullable = false)
    private int versionCible;
    @Column(nullable = false, columnDefinition = "text")
    private String motif;
    @Column(nullable = false, columnDefinition = "text")
    private String snapshot;
    @Column(nullable = false)
    private String statut = "EN_ATTENTE_FINANCE";
    @Column(name = "cree_par", nullable = false)
    private String creePar;
    @Column(name = "cree_le", nullable = false)
    private LocalDateTime creeLe = LocalDateTime.now();
    @Column(name = "decide_par")
    private String decidePar;
    @Column(name = "decide_le")
    private LocalDateTime decideLe;
    @Column(name = "motif_decision", columnDefinition = "text")
    private String motifDecision;
}
