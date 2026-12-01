package com.uts.taller.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "bahias")
public class BahiaTaller {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String codigo;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoBahia estado = EstadoBahia.DISPONIBLE;

    /** Orden que la ocupa en este momento (null si no está ocupada). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "orden_actual_id")
    private OrdenServicio ordenActual;

    protected BahiaTaller() {
        // requerido por JPA
    }

    public BahiaTaller(String codigo, String nombre) {
        if (codigo == null || codigo.isBlank() || nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("La bahía requiere código y nombre.");
        }
        this.codigo = codigo.trim().toUpperCase();
        this.nombre = nombre.trim();
    }

    public boolean estaDisponible() {
        return estado == EstadoBahia.DISPONIBLE;
    }

    /** RN-01: asignar una bahía OCUPADA o en MANTENIMIENTO lanza ReglaNegocioException. */
    public void ocupar(OrdenServicio orden) {
        if (estado == EstadoBahia.OCUPADA) {
            throw new ReglaNegocioException("La bahía " + codigo + " ya está ocupada por otro vehículo.");
        }
        if (estado == EstadoBahia.MANTENIMIENTO) {
            throw new ReglaNegocioException("La bahía " + codigo + " está en mantenimiento.");
        }
        this.estado = EstadoBahia.OCUPADA;
        this.ordenActual = orden;
    }

    public void liberar() {
        this.estado = EstadoBahia.DISPONIBLE;
        this.ordenActual = null;
    }

    /** Libera la bahía solo si la sigue ocupando esa orden (evita liberar la bahía de otro vehículo). */
    void liberarSiAtiende(OrdenServicio orden) {
        if (estado == EstadoBahia.OCUPADA && ordenActual == orden) {
            liberar();
        }
    }

    public void ponerEnMantenimiento() {
        if (estado == EstadoBahia.OCUPADA) {
            throw new ReglaNegocioException("No se puede poner en mantenimiento una bahía ocupada.");
        }
        this.estado = EstadoBahia.MANTENIMIENTO;
    }

    public void habilitar() {
        if (estado == EstadoBahia.MANTENIMIENTO) {
            this.estado = EstadoBahia.DISPONIBLE;
        }
    }

    /** Solo el encargado de patio manda una bahía a mantenimiento. */
    public void ponerEnMantenimiento(Usuario usuario) {
        exigirEncargadoDePatio(usuario, "Solo el encargado de patio puede poner una bahía en mantenimiento.");
        ponerEnMantenimiento();
    }

    /** Solo el encargado de patio vuelve a habilitar una bahía en mantenimiento. */
    public void habilitar(Usuario usuario) {
        exigirEncargadoDePatio(usuario, "Solo el encargado de patio puede habilitar una bahía.");
        if (estado != EstadoBahia.MANTENIMIENTO) {
            throw new ReglaNegocioException("La bahía " + codigo + " no está en mantenimiento.");
        }
        habilitar();
    }

    private static void exigirEncargadoDePatio(Usuario usuario, String mensaje) {
        if (usuario == null || !usuario.isActivo() || !usuario.tieneRol(Rol.ENCARGADO_PATIO)) {
            throw new ReglaNegocioException(mensaje);
        }
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public EstadoBahia getEstado() { return estado; }
    public OrdenServicio getOrdenActual() { return ordenActual; }
}
