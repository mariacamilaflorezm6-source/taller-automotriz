package com.uts.taller.domain;

public enum EstadoBahia {
    DISPONIBLE("Disponible"),
    OCUPADA("Ocupada"),
    MANTENIMIENTO("En mantenimiento");

    private final String etiqueta;

    EstadoBahia(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
