package com.mrtovo.backend.achat.bloc4.repository;

import com.mrtovo.backend.achat.bloc4.entity.BonReception;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface BonReceptionRepository extends JpaRepository<BonReception, Long> {
    List<BonReception> findByBonCommandeId(Long id);
    boolean existsByBonCommandeId(Long id);

    @Query("""
            select b.bonCommande.id as bonCommandeId,
                   l.ligneCommande.id as ligneCommandeId,
                   sum(l.acceptee) as quantiteAcceptee
            from BonReception b join b.lignes l
            where b.statut = 'VALIDE'
            group by b.bonCommande.id, l.ligneCommande.id
            """)
    List<CumulAccepteProjection> cumulsAcceptesTousBC();

    @Query("""
            select b.bonCommande.id as bonCommandeId,
                   l.ligneCommande.id as ligneCommandeId,
                   sum(l.acceptee) as quantiteAcceptee
            from BonReception b join b.lignes l
            where b.statut = 'VALIDE' and b.bonCommande.id = :bcId
            group by b.bonCommande.id, l.ligneCommande.id
            """)
    List<CumulAccepteProjection> cumulsAcceptesBC(@Param("bcId") Long bcId);
}
