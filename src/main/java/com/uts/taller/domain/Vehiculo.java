package com.uts.taller.domain;

import jakarta.persistence.*;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "vehiculos")
public class Vehiculo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String placa;

    @Column(nullable = false, length = 60)
    private String marca;

    @Column(nullable = false, length = 60)
    private String modelo;

    @Column(nullable = false)
    private int anio;

    @Column(length = 40)
    private String color;

    @Column(nullable = false, length = 120)
    private String propietario;

    @Column(length = 30)
    private String telefono;

    @OneToMany(mappedBy = "vehiculo")
    private List<OrdenServicio> ordenes = new ArrayList<>();

    protected Vehiculo() {
        // requerido por JPA
    }

    /** HU-05: registra un vehículo con su placa (única). */
    public static Vehiculo registrar(String placa, String marca, String modelo, int anio,
                                     String color, String propietario, String telefono) {
        String p = normalizarPlaca(placa);
        if (!p.matches("[A-Z0-9]{5,7}")) {
            throw new ReglaNegocioException("La placa debe tener entre 5 y 7 letras o números (ej. ABC123).");
        }
        if (marca == null || marca.isBlank() || modelo == null || modelo.isBlank()) {
            throw new ReglaNegocioException("La marca y el modelo son obligatorios.");
        }
        if (anio < 1950 || anio > Year.now().getValue() + 1) {
            throw new ReglaNegocioException("El año del vehículo no es válido.");
        }
        if (propietario == null || propietario.isBlank()) {
            throw new ReglaNegocioException("El propietario es obligatorio.");
        }
        Vehiculo v = new Vehiculo();
        v.placa = p;
        v.marca = marca.trim();
        v.modelo = modelo.trim();
        v.anio = anio;
        v.color = (color == null || color.isBlank()) ? null : color.trim();
        v.propietario = propietario.trim();
        v.telefono = (telefono == null || telefono.isBlank()) ? null : telefono.trim();
        return v;
    }

    public static String normalizarPlaca(String placa) {
        return placa == null ? "" : placa.trim().replace("-", "").replace(" ", "").toUpperCase();
    }

    /** Solo puede haber una orden abierta (no CERRADA) por vehículo. */
    public boolean tieneOrdenAbierta() {
        return ordenes.stream().anyMatch(o -> o.getEstado() != EstadoOrden.CERRADA);
    }

    /** HU-06 · RN-01: abre una orden de ingreso en estado ABIERTA. */
    public OrdenServicio abrirOrden(String codigo, String titulo, String descripcion,
                                    TipoServicio tipo, Usuario asesor) {
        if (tieneOrdenAbierta()) {
            throw new ReglaNegocioException("El vehículo " + placa + " ya tiene una orden abierta.");
        }
        OrdenServicio orden = new OrdenServicio(codigo, titulo, descripcion, tipo, this, asesor);
        ordenes.add(orden);
        return orden;
    }

    public Long getId() { return id; }
    public String getPlaca() { return placa; }
    public String getMarca() { return marca; }
    public String getModelo() { return modelo; }
    public int getAnio() { return anio; }
    public String getColor() { return color; }
    public String getPropietario() { return propietario; }
    public String getTelefono() { return telefono; }
    public List<OrdenServicio> getOrdenes() { return List.copyOf(ordenes); }
}
