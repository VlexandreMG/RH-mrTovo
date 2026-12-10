package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.Facture;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FactureRepository extends JpaRepository<Facture, Long> {

    boolean existsByNumeroFournisseurIgnoreCase(String numeroFournisseur);

    Optional<Facture> findByNumeroFournisseurIgnoreCase(String numeroFournisseur);

    List<Facture> findAllByOrderByDateFactureDescIdDesc();

    List<Facture> findByBonReceptionIdOrderByIdAsc(Long bonReceptionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Facture f where f.id = :id")
    Optional<Facture> findByIdForUpdate(@Param("id") Long id);
}
