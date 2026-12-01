package com.uts.taller.domain;

/** Ciclo de vida de la orden (RN-01). El orden de declaración ES el orden del ciclo. */
public enum EstadoOrden {
    ABIERTA("Abierta"),
    EN_DIAGNOSTICO("En diagnóstico"),
    EN_REPARACION("En reparación"),
    LISTA_ENTREGA("Lista para entrega"),
    CERRADA("Cerrada");

    private final String etiqueta;

    EstadoOrden(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    /** Estado inmediatamente anterior en el ciclo, o null si es el primero. */
    public EstadoOrden anterior() {
        return ordinal() == 0 ? null : values()[ordinal() - 1];
    }
}
