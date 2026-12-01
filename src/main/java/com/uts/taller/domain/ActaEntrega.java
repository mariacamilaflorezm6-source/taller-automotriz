package com.uts.taller.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Acta de entrega: quién autorizó, quién recibe el vehículo y cuándo. Solo una por orden (RN-05). */
@Entity
@Table(name = "actas_entrega")
public class ActaEntrega {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id", nullable = false, unique = true, updatable = false)
    private OrdenServicio orden;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaHora;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autorizada_por_id", nullable = false, updatable = false)
    private Usuario autorizadaPor;

    @Column(nullable = false, length = 120, updatable = false)
    private String entregadaA;

    @Column(length = 500, updatable = false)
    private String observaciones;

    protected ActaEntrega() {
        // requerido por JPA
    }

    private ActaEntrega(OrdenServicio orden, Usuario jefe, String entregadaA, String observaciones) {
        this.orden = orden;
        this.autorizadaPor = jefe;
        this.entregadaA = entregadaA.trim();
        this.observaciones = (observaciones == null || observaciones.isBlank()) ? null : observaciones.trim();
        this.fechaHora = LocalDateTime.now();
    }

    public static ActaEntrega generar(OrdenServicio orden, Usuario jefe, String entregadoA) {
        return generar(orden, jefe, entregadoA, null);
    }

    /** Se genera al cerrar la orden. Si la orden ya tiene acta se rechaza: solo existe una por orden. */
    public static ActaEntrega generar(OrdenServicio orden, Usuario jefe, String entregadoA, String observaciones) {
        if (orden == null) {
            throw new ReglaNegocioException("El acta requiere una orden.");
        }
        if (orden.getEstado() != EstadoOrden.CERRADA) {
            throw new ReglaNegocioException("El acta de entrega se genera al cerrar la orden.");
        }
        if (jefe == null || !jefe.isActivo() || !jefe.tieneRol(Rol.JEFE_TALLER)) {
            throw new ReglaNegocioException("Solo el jefe de taller autoriza el acta de entrega.");
        }
        if (entregadoA == null || entregadoA.isBlank()) {
            throw new ReglaNegocioException("El acta debe indicar quién recibe el vehículo.");
        }
        if (orden.getActa() != null) {
            throw new ReglaNegocioException("La orden " + orden.getCodigo() + " ya tiene acta de entrega: solo puede haber una.");
        }
        ActaEntrega acta = new ActaEntrega(orden, jefe, entregadoA, observaciones);
        orden.vincularActa(acta);
        return acta;
    }

    public Long getId() { return id; }
    public OrdenServicio getOrden() { return orden; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public Usuario getAutorizadaPor() { return autorizadaPor; }
    public String getEntregadaA() { return entregadaA; }
    public String getObservaciones() { return observaciones; }
}
