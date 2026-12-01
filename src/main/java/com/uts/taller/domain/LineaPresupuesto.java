package com.uts.taller.domain;

import java.math.BigDecimal;

/**
 * Una línea que se quiere agregar al presupuesto (todavía sin validar ni guardar).
 * {@code cantidad} son horas (mano de obra) o unidades (repuesto).
 */
public record LineaPresupuesto(String descripcion, TipoDetalle tipo, BigDecimal cantidad, BigDecimal precioUnitario) {
}
