package com.uts.taller.repository;

import com.uts.taller.domain.BahiaTaller;
import com.uts.taller.domain.EstadoBahia;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BahiaTallerRepository extends JpaRepository<BahiaTaller, Long> {

    List<BahiaTaller> findAllByOrderByCodigoAsc();

    List<BahiaTaller> findByEstadoOrderByCodigoAsc(EstadoBahia estado);

    long countByEstado(EstadoBahia estado);
}
