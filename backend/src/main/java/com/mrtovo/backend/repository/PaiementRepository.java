package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    boolean existsByReferenceIgnoreCase(String reference);

    List<Paiement> findAllByOrderByDatePaiementDescIdDesc();
}
