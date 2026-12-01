package com.uts.taller.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Línea del presupuesto (mano de obra o repuesto). Nunca se borra: se ANULA con autorización y motivo (RN-03).
 * Todos los importes son BigDecimal con redondeo HALF_UP a 2 decimales (RN-02).
 */
@Entity
@Table(name = "detalles_reparacion")
public class DetalleReparacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id", nullable = false, updatable = false)
    private OrdenServicio orden;

    @Column(nullable = false, length = 200, updatable = false)
    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private TipoDetalle tipo;

    /** Horas (mano de obra) o unidades (repuesto). */
    @Column(nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal cantidad;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal precioUnitario;

    @Column(nullable = false)
    private boolean aprobado;

    @Column(nullable = false)
    private boolean anulado;

    /** Quien aprobó o anuló la línea: sostiene la auditoría. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "autorizado_por_id")
    private Usuario autorizadoPor;

    @Column(length = 300)
    private String motivoAnulacion;

    private LocalDateTime fechaAnulacion;

    protected DetalleReparacion() {
        // requerido por JPA
    }

    /** Valida y crea la línea. Si algo es inválido lanza ReglaNegocioException. */
    DetalleReparacion(OrdenServicio orden, LineaPresupuesto linea, int numeroLinea) {
        if (linea == null) {
            throw new ReglaNegocioException("Línea " + numeroLinea + ": datos vacíos.");
        }
        if (linea.descripcion() == null || linea.descripcion().isBlank()) {
            throw new ReglaNegocioException("Línea " + numeroLinea + ": la descripción es obligatoria.");
        }
        if (linea.tipo() == null) {
            throw new ReglaNegocioException("Línea " + numeroLinea + ": indique si es mano de obra o repuesto.");
        }
        if (linea.cantidad() == null || linea.precioUnitario() == null) {
            throw new ReglaNegocioException("Línea " + numeroLinea + ": la cantidad y el precio son obligatorios.");
        }
        BigDecimal cant = linea.cantidad().setScale(2, RoundingMode.HALF_UP);
        BigDecimal precio = linea.precioUnitario().setScale(2, RoundingMode.HALF_UP);
        if (cant.signum() <= 0) {
            throw new ReglaNegocioException("Línea " + numeroLinea + ": la cantidad debe ser mayor que cero.");
        }
        if (precio.signum() < 0) {
            throw new ReglaNegocioException("Línea " + numeroLinea + ": el precio no puede ser negativo.");
        }
        if (precio.signum() == 0) {
            throw new ReglaNegocioException("Línea " + numeroLinea + ": el precio debe ser mayor que cero.");
        }
        this.orden = orden;
        this.descripcion = linea.descripcion().trim();
        this.tipo = linea.tipo();
        this.cantidad = cant;
        this.precioUnitario = precio;
    }

    /** cantidad × precio unitario, a 2 decimales (HALF_UP). */
    public BigDecimal subtotal() {
        return importe().setScale(2, RoundingMode.HALF_UP);
    }

    /** Importe exacto (sin redondear): el redondeo se aplica una sola vez, sobre la suma. */
    BigDecimal importe() {
        return cantidad.multiply(precioUnitario);
    }

    void aprobar(Usuario jefe) {
        if (anulado) {
            return;
        }
        this.aprobado = true;
        this.autorizadoPor = jefe;
    }

    /** Anula la línea (JEFE_TALLER o ADMIN), exigiendo autorizadoPor y motivo. Lo invoca OrdenServicio. */
    void anular(Usuario usuario, String motivo) {
        if (usuario == null || !usuario.isActivo() || !usuario.tieneRol(Rol.JEFE_TALLER, Rol.ADMIN)) {
            throw new ReglaNegocioException("Solo el jefe de taller o el administrador pueden anular registros técnicos.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new ReglaNegocioException("Debe indicar el motivo de la anulación.");
        }
        if (anulado) {
            throw new ReglaNegocioException("La línea ya está anulada.");
        }
        this.anulado = true;
        this.aprobado = false;
        this.autorizadoPor = usuario;
        this.motivoAnulacion = motivo.trim();
        this.fechaAnulacion = LocalDateTime.now();
    }

    /** Los registros técnicos no se eliminan nunca: se anulan con autorización y motivo. */
    public void eliminarPor(Usuario usuario) {
        throw new ReglaNegocioException("Los registros técnicos no se eliminan"
                + (aprobado ? " (esta línea está aprobada)" : "") + ": anúlelos con autorización y motivo.");
    }

    public Long getId() { return id; }
    public OrdenServicio getOrden() { return orden; }
    public String getDescripcion() { return descripcion; }
    public TipoDetalle getTipo() { return tipo; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public boolean isAprobado() { return aprobado; }
    public boolean isAnulado() { return anulado; }
    public Usuario getAutorizadoPor() { return autorizadoPor; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
    public LocalDateTime getFechaAnulacion() { return fechaAnulacion; }
}
