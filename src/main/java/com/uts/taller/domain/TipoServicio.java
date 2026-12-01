package com.uts.taller.domain;

public enum TipoServicio {
    MANTENIMIENTO_PREVENTIVO("Mantenimiento preventivo"),
    DIAGNOSTICO_GENERAL("Diagnóstico general"),
    REPARACION_MECANICA("Reparación mecánica"),
    REPARACION_ELECTRICA("Reparación eléctrica"),
    LATONERIA_Y_PINTURA("Latonería y pintura");

    private final String etiqueta;

    TipoServicio(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
