package com.mrtovo.backend.repository;

import com.mrtovo.backend.entity.DemandeAchat;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DemandeAchatRepository extends JpaRepository<DemandeAchat, Long> {
    @Query("SELECT d FROM DemandeAchat d WHERE d.statutDemandeAchat.id = 2")
    List<DemandeAchat> findAllByStatutDemandeAchatPourStock();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DemandeAchat d WHERE d.id = :demandeAchatId")
    Optional<DemandeAchat> findByIdForUpdate(@Param("demandeAchatId") Long demandeAchatId);
}
