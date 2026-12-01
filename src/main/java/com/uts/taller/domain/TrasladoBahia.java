package com.uts.taller.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Registro inmutable de un traslado interno: origen, destino, usuario, fecha y hora (RN-04). */
@Entity
@Table(name = "traslados_bahia")
public class TrasladoBahia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id", nullable = false, updatable = false)
    private OrdenServicio orden;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "origen_id", nullable = false, updatable = false)
    private BahiaTaller origen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destino_id", nullable = false, updatable = false)
    private BahiaTaller destino;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "realizado_por_id", nullable = false, updatable = false)
    private Usuario realizadoPor;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaHora;

    protected TrasladoBahia() {
        // requerido por JPA
    }

    TrasladoBahia(OrdenServicio orden, BahiaTaller origen, BahiaTaller destino, Usuario realizadoPor) {
        this.orden = orden;
        this.origen = origen;
        this.destino = destino;
        this.realizadoPor = realizadoPor;
        this.fechaHora = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public OrdenServicio getOrden() { return orden; }
    public BahiaTaller getOrigen() { return origen; }
    public BahiaTaller getDestino() { return destino; }
    public Usuario getRealizadoPor() { return realizadoPor; }
    public LocalDateTime getFechaHora() { return fechaHora; }
}
