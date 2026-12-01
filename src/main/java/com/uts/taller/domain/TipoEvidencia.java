package com.uts.taller.domain;

import java.util.Arrays;
import java.util.List;

/** Tipo de evidencia fotográfica y el único rol autorizado a registrarla (matriz RN-03). */
public enum TipoEvidencia {
    INGRESO("Ingreso", Rol.ASESOR_SERVICIO),
    DIAGNOSTICO("Diagnóstico", Rol.MECANICO),
    REPARACION("Reparación", Rol.MECANICO),
    ENTREGA("Entrega", Rol.ENCARGADO_PATIO);

    private final String etiqueta;
    private final Rol rolPermitido;

    TipoEvidencia(String etiqueta, Rol rolPermitido) {
        this.etiqueta = etiqueta;
        this.rolPermitido = rolPermitido;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public Rol getRolPermitido() {
        return rolPermitido;
    }

    public boolean permiteA(Rol rol) {
        return rol == rolPermitido;
    }

    /** Tipos de evidencia que un rol puede registrar (vacío si ninguno). */
    public static List<TipoEvidencia> paraRol(Rol rol) {
        return Arrays.stream(values()).filter(t -> t.permiteA(rol)).toList();
    }
}
