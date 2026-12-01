package com.uts.taller.form;

import jakarta.validation.constraints.*;

public class VehiculoForm {

    @NotBlank(message = "La placa es obligatoria")
    @Pattern(regexp = "^[A-Za-z0-9\\- ]{5,8}$", message = "Placa no válida (ej. ABC123)")
    private String placa;

    @NotBlank(message = "La marca es obligatoria")
    @Size(max = 60, message = "Máximo 60 caracteres")
    private String marca;

    @NotBlank(message = "El modelo es obligatorio")
    @Size(max = 60, message = "Máximo 60 caracteres")
    private String modelo;

    @NotNull(message = "El año es obligatorio")
    @Min(value = 1950, message = "El año debe ser 1950 o posterior")
    @Max(value = 2100, message = "Año no válido")
    private Integer anio;

    @Size(max = 40, message = "Máximo 40 caracteres")
    private String color;

    @NotBlank(message = "El propietario es obligatorio")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String propietario;

    @Size(max = 30, message = "Máximo 30 caracteres")
    private String telefono;

    public String getPlaca() { return placa; }
    public void setPlaca(String placa) { this.placa = placa; }
    public String getMarca() { return marca; }
    public void setMarca(String marca) { this.marca = marca; }
    public String getModelo() { return modelo; }
    public void setModelo(String modelo) { this.modelo = modelo; }
    public Integer getAnio() { return anio; }
    public void setAnio(Integer anio) { this.anio = anio; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getPropietario() { return propietario; }
    public void setPropietario(String propietario) { this.propietario = propietario; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
}
