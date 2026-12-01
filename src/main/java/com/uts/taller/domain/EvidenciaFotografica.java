package com.uts.taller.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.Year;

/**
 * Evidencia fotográfica de una orden. Es INMUTABLE: no tiene métodos que la modifiquen y la orden
 * nunca propaga su borrado. Un error se corrige registrando una nueva evidencia (RN-03).
 */
@Entity
@Table(name = "evidencias_fotograficas")
public class EvidenciaFotografica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Código único, p. ej. EVD-2026-000123. */
    @Column(nullable = false, unique = true, length = 20, updatable = false)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private TipoEvidencia tipo;

    /** Nombre del archivo guardado en el servidor. */
    @Column(nullable = false, length = 120, updatable = false)
    private String rutaArchivo;

    @Column(length = 300, updatable = false)
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id", nullable = false, updatable = false)
    private OrdenServicio orden;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subida_por_id", nullable = false, updatable = false)
    private Usuario subidaPor;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaHora;

    protected EvidenciaFotografica() {
        // requerido por JPA
    }

    /** Solo se crea desde {@link OrdenServicio#agregarEvidencia}, que valida la matriz de autorización. */
    EvidenciaFotografica(String codigo, TipoEvidencia tipo, String rutaArchivo, String descripcion,
                         OrdenServicio orden, Usuario subidaPor) {
        this.codigo = codigo;
        this.tipo = tipo;
        this.rutaArchivo = rutaArchivo;
        this.descripcion = (descripcion == null || descripcion.isBlank()) ? null : descripcion.trim();
        this.orden = orden;
        this.subidaPor = subidaPor;
        this.fechaHora = LocalDateTime.now();
    }

    /** Código legible: EVD-2026-000123. */
    public static String generarCodigo(long consecutivo) {
        return String.format("EVD-%d-%06d", Year.now().getValue(), consecutivo);
    }

    public boolean esDeIngreso() {
        return tipo == TipoEvidencia.INGRESO;
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public TipoEvidencia getTipo() { return tipo; }
    public String getRutaArchivo() { return rutaArchivo; }
    public String getDescripcion() { return descripcion; }
    public OrdenServicio getOrden() { return orden; }
    public Usuario getSubidaPor() { return subidaPor; }
    public LocalDateTime getFechaHora() { return fechaHora; }
}
