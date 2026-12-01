package com.uts.taller.repository;

import com.uts.taller.domain.EstadoOrden;
import com.uts.taller.domain.OrdenServicio;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OrdenServicioRepository
        extends JpaRepository<OrdenServicio, Long>, JpaSpecificationExecutor<OrdenServicio> {

    @EntityGraph(attributePaths = {"vehiculo", "asesor", "bahia"})
    List<OrdenServicio> findAllByOrderByFechaIngresoDesc();

    long countByEstadoNot(EstadoOrden estado);

    long countByEstado(EstadoOrden estado);

    /** Órdenes en un estado dado (p. ej. LISTA_ENTREGA para el patio y el jefe). */
    @EntityGraph(attributePaths = {"vehiculo", "bahia"})
    List<OrdenServicio> findByEstadoOrderByFechaIngresoAsc(EstadoOrden estado);

    /** Órdenes abiertas que todavía no tienen bahía (pendientes de ubicar en el patio). */
    @EntityGraph(attributePaths = {"vehiculo"})
    List<OrdenServicio> findByBahiaIsNullAndEstadoNotOrderByFechaIngresoAsc(EstadoOrden estado);
}
