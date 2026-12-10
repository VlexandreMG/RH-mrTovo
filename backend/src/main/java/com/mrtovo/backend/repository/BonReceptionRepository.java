package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.BonReception;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BonReceptionRepository extends JpaRepository<BonReception, Long> {

    boolean existsByNumeroIgnoreCase(String numero);

    Optional<BonReception> findByNumeroIgnoreCase(String numero);

    List<BonReception> findAllByOrderByDateReceptionDescIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from BonReception b where b.id = :id")
    Optional<BonReception> findByIdForUpdate(@Param("id") Long id);
}
