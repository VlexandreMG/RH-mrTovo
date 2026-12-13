package com.mrtovo.backend.achat.bloc4.repository;

import com.mrtovo.backend.achat.bloc4.entity.AvenantBonCommande;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AvenantBonCommandeRepository extends JpaRepository<AvenantBonCommande, Long> {
    boolean existsByBonCommandeIdAndStatut(Long bonCommandeId, String statut);
    List<AvenantBonCommande> findByBonCommandeIdOrderByVersionCible(Long bonCommandeId);
}
