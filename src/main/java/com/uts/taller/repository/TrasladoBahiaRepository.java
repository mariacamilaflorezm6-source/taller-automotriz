package com.uts.taller.repository;

import com.uts.taller.domain.TrasladoBahia;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrasladoBahiaRepository extends JpaRepository<TrasladoBahia, Long> {

    @EntityGraph(attributePaths = {"orden", "orden.vehiculo", "origen", "destino", "realizadoPor"})
    List<TrasladoBahia> findTop10ByOrderByFechaHoraDesc();
}
