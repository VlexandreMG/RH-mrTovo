package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.Avoir;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AvoirRepository extends JpaRepository<Avoir, Long> {

    List<Avoir> findByFactureIdOrderByIdAsc(Long factureId);
}
