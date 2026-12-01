package com.uts.taller.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Registro inmutable de un hecho de la orden: alimenta la línea de tiempo de auditoría. */
@Entity
@Table(name = "eventos_orden")
public class EventoOrden {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id", nullable = false, updatable = false)
    private OrdenServicio orden;

    @Column(nullable = false, length = 300, updatable = false)
    private String accion;

    /** Quién lo hizo (null si fue una transición sin usuario). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", updatable = false)
    private Usuario usuario;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaHora;

    protected EventoOrden() {
        // requerido por JPA
    }

    EventoOrden(OrdenServicio orden, String accion, Usuario usuario) {
        this.orden = orden;
        this.accion = accion.length() > 300 ? accion.substring(0, 300) : accion;
        this.usuario = usuario;
        this.fechaHora = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public OrdenServicio getOrden() { return orden; }
    public String getAccion() { return accion; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getFechaHora() { return fechaHora; }
}
