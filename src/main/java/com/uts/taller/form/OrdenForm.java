package com.uts.taller.form;

import com.uts.taller.domain.TipoServicio;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class OrdenForm {

    @NotNull(message = "Seleccione un vehículo")
    private Long vehiculoId;

    @NotNull(message = "Seleccione el tipo de servicio")
    private TipoServicio tipo;

    @NotBlank(message = "El título es obligatorio")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String titulo;

    @Size(max = 1000, message = "Máximo 1000 caracteres")
    private String descripcion;

    public Long getVehiculoId() { return vehiculoId; }
    public void setVehiculoId(Long vehiculoId) { this.vehiculoId = vehiculoId; }
    public TipoServicio getTipo() { return tipo; }
    public void setTipo(TipoServicio tipo) { this.tipo = tipo; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
}
