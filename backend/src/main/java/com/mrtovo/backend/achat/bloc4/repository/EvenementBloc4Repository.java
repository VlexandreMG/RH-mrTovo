package com.mrtovo.backend.achat.bloc4.repository;
import com.mrtovo.backend.achat.bloc4.entity.EvenementBloc4; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface EvenementBloc4Repository extends JpaRepository<EvenementBloc4,Long> { List<EvenementBloc4> findByStatutOrderById(String statut); }
