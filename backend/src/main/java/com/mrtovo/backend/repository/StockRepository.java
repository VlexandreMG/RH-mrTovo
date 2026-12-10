package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.Stock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long> {
    @Query("SELECT s FROM Stock s WHERE s.produit.id = :produitId")
    Optional<Stock> findStockByProduitId(@Param("produitId") Long produitId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Stock s WHERE s.produit.id = :produitId")
    Optional<Stock> findStockByProduitIdForUpdate(@Param("produitId") Long produitId);
}
