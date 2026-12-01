package com.uts.taller.domain;

public enum Rol {
    ADMIN("Administrador"),
    ASESOR_SERVICIO("Asesor de servicio"),
    MECANICO("Mecánico"),
    ENCARGADO_PATIO("Encargado de patio"),
    JEFE_TALLER("Jefe de taller");

    private final String etiqueta;

    Rol(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
