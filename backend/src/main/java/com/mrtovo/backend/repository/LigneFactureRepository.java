package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.LigneFacture;
import com.mrtovo.backend.entity.TypeLigneFacture;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface LigneFactureRepository extends JpaRepository<LigneFacture, Long> {

    @Query("""
            select coalesce(sum(l.quantite), 0)
            from LigneFacture l
            where l.facture.bonReception.id = :bonReceptionId
              and l.produit.id = :produitId
              and l.type = :type
            """)
    BigDecimal quantiteDejaFacturee(@Param("bonReceptionId") Long bonReceptionId,
                                    @Param("produitId") Long produitId,
                                    @Param("type") TypeLigneFacture type);
}
