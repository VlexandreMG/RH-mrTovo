package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.Produit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProduitRepository extends JpaRepository<Produit, Long> {
    boolean existsByNomIgnoreCase(String nom);
}
