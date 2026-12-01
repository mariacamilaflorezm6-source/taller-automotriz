package com.uts.taller.domain;

public enum TipoDetalle {
    MANO_DE_OBRA("Mano de obra", "Horas", "Tarifa por hora"),
    REPUESTO("Repuesto", "Cantidad", "Precio unitario");

    private final String etiqueta;
    private final String unidad;
    private final String precioEtiqueta;

    TipoDetalle(String etiqueta, String unidad, String precioEtiqueta) {
        this.etiqueta = etiqueta;
        this.unidad = unidad;
        this.precioEtiqueta = precioEtiqueta;
    }

    public String getEtiqueta() { return etiqueta; }
    public String getUnidad() { return unidad; }
    public String getPrecioEtiqueta() { return precioEtiqueta; }
}
