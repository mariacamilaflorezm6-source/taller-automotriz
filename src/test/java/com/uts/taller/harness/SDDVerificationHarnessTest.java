package com.uts.taller.harness;

import static org.junit.jupiter.api.Assertions.*;

import com.uts.taller.domain.*;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Arnés de verificación SDD (pruebas unitarias de dominio: sin Spring ni Mockito).
 *   Sprint 1: RN-01 (T01–T05)
 *   Sprint 2: RN-03 (T11–T14) y RN-04 (T15–T18)
 *   Sprint 3: RN-02 (T06–T10) y RN-05 (T19–T22)
 * Si fallan, el defecto está en el dominio.
 */
class SDDVerificationHarnessTest {

    private Usuario asesor;
    private Usuario mecanico;
    private Usuario patio;
    private Usuario jefe;
    private Usuario admin;
    private Vehiculo vehiculo;
    private OrdenServicio orden;
    private BahiaTaller bahia;
    private int consecutivo;

    @BeforeEach
    void preparar() {
        asesor = Usuario.crear("asesor", "$2a$hash", "Andrés Asesor", null, Rol.ASESOR_SERVICIO);
        mecanico = Usuario.crear("mecanico", "$2a$hash", "Mario Mecánico", null, Rol.MECANICO);
        patio = Usuario.crear("patio", "$2a$hash", "Paula Patio", null, Rol.ENCARGADO_PATIO);
        jefe = Usuario.crear("jefe", "$2a$hash", "Jorge Jefe", null, Rol.JEFE_TALLER);
        admin = Usuario.crear("admin", "$2a$hash", "Ana Admin", null, Rol.ADMIN);
        vehiculo = Vehiculo.registrar("abc-123", "Chevrolet", "Spark", 2018, "Rojo", "Carlos Pérez", "300");
        orden = vehiculo.abrirOrden("OS-2026-0001", "Ruido en frenos", "Chirrido al frenar",
                TipoServicio.REPARACION_MECANICA, asesor);
        bahia = new BahiaTaller("B01", "Bahía 1");
        consecutivo = 0;
    }

    // ---------------------------------------------------------------- ayudas

    private String codigoEvidencia() {
        return EvidenciaFotografica.generarCodigo(++consecutivo);
    }

    private void fotoDeIngreso(OrdenServicio o) {
        o.agregarEvidencia(codigoEvidencia(), TipoEvidencia.INGRESO, "foto.jpg", "Frente del vehículo", asesor);
    }

    /** 2,5 h × 40.000 + 2 und × 85.000,50 = 270.001,00 */
    private List<LineaPresupuesto> lineas() {
        return List.of(
                new LineaPresupuesto("Cambio de pastillas", TipoDetalle.MANO_DE_OBRA,
                        new BigDecimal("2.5"), new BigDecimal("40000")),
                new LineaPresupuesto("Pastillas de freno", TipoDetalle.REPUESTO,
                        new BigDecimal("2"), new BigDecimal("85000.50")));
    }

    private LineaPresupuesto linea(String cantidad, String precio) {
        return new LineaPresupuesto("Línea", TipoDetalle.REPUESTO, new BigDecimal(cantidad), new BigDecimal(precio));
    }

    private void hastaEnReparacion(OrdenServicio o) {
        fotoDeIngreso(o);
        if (o.getBahia() == null) {
            o.asignarBahia(new BahiaTaller("B" + (90 + (++consecutivo)), "Bahía auxiliar"), patio);
        }
        o.iniciarDiagnostico(mecanico);
        o.registrarDiagnostico("Pastillas gastadas", mecanico);
        o.agregarDetalles(lineas(), mecanico);
        o.iniciarReparacion();
    }

    private void hastaListaEntrega(OrdenServicio o) {
        hastaEnReparacion(o);
        o.marcarListaEntrega(mecanico);
    }

    private void aprobada(OrdenServicio o) {
        hastaListaEntrega(o);
        o.aprobar(jefe);
    }

    private void entregaRegistrada(OrdenServicio o) {
        aprobada(o);
        o.agregarEvidencia(codigoEvidencia(), TipoEvidencia.ENTREGA, "entrega.jpg", null, patio);
        o.registrarEntrega("Carlos Pérez", patio);
    }

    private void cerrada(OrdenServicio o) {
        aprobada(o);
        o.cerrar(jefe);
    }

    private OrdenServicio otraOrden(String placa, String codigo) {
        Vehiculo otro = Vehiculo.registrar(placa, "Renault", "Logan", 2020, null, "Luisa Gómez", null);
        return otro.abrirOrden(codigo, "Revisión", null, TipoServicio.DIAGNOSTICO_GENERAL, asesor);
    }

    // =====================================================================
    // SPRINT 1 · RN-01
    // =====================================================================

    @Test
    void T01_la_orden_nace_ABIERTA_y_recorre_el_ciclo_completo_en_orden() {
        assertEquals(EstadoOrden.ABIERTA, orden.getEstado());
        fotoDeIngreso(orden);
        orden.asignarBahia(bahia, patio);
        orden.iniciarDiagnostico(mecanico);
        assertEquals(EstadoOrden.EN_DIAGNOSTICO, orden.getEstado());
        orden.registrarDiagnostico("Pastillas gastadas", mecanico);
        orden.agregarDetalles(lineas(), mecanico);
        orden.iniciarReparacion();
        assertEquals(EstadoOrden.EN_REPARACION, orden.getEstado());
        orden.marcarListaEntrega(mecanico);
        assertEquals(EstadoOrden.LISTA_ENTREGA, orden.getEstado());
        orden.aprobar(jefe);
        orden.cerrar(jefe);
        assertEquals(EstadoOrden.CERRADA, orden.getEstado());
    }

    @Test
    void T02_no_se_puede_saltar_un_paso_ni_retroceder() {
        fotoDeIngreso(orden);
        assertThrows(ReglaNegocioException.class, () -> orden.iniciarReparacion());   // ABIERTA -> EN_REPARACION
        assertThrows(ReglaNegocioException.class, () -> orden.marcarListaEntrega());  // ABIERTA -> LISTA_ENTREGA
        assertThrows(ReglaNegocioException.class, () -> orden.cerrar(jefe));          // ABIERTA -> CERRADA
        assertEquals(EstadoOrden.ABIERTA, orden.getEstado());

        orden.iniciarDiagnostico();
        assertThrows(ReglaNegocioException.class, () -> orden.iniciarDiagnostico());  // repetir = retroceso/duplicado
        assertEquals(EstadoOrden.EN_DIAGNOSTICO, orden.getEstado());
    }

    @Test
    void T03_asignar_una_bahia_disponible_la_deja_OCUPADA() {
        assertTrue(bahia.estaDisponible());
        orden.asignarBahia(bahia);
        assertEquals(EstadoBahia.OCUPADA, bahia.getEstado());
        assertSame(bahia, orden.getBahia());
        assertSame(orden, bahia.getOrdenActual());
    }

    @Test
    void T04_asignar_una_bahia_OCUPADA_o_en_MANTENIMIENTO_lanza_ReglaNegocioException() {
        orden.asignarBahia(bahia);

        OrdenServicio orden2 = otraOrden("XYZ987", "OS-2026-0002");
        assertThrows(ReglaNegocioException.class, () -> orden2.asignarBahia(bahia));   // ocupada
        assertNull(orden2.getBahia());

        BahiaTaller enMantenimiento = new BahiaTaller("B02", "Bahía 2");
        enMantenimiento.ponerEnMantenimiento();
        assertThrows(ReglaNegocioException.class, () -> orden2.asignarBahia(enMantenimiento));
        assertEquals(EstadoBahia.MANTENIMIENTO, enMantenimiento.getEstado());
    }

    @Test
    void T05_cerrar_libera_la_bahia_y_cerrar_de_nuevo_es_idempotente() {
        orden.asignarBahia(bahia);
        cerrada(orden);
        assertEquals(EstadoBahia.DISPONIBLE, bahia.getEstado());
        assertNull(bahia.getOrdenActual());

        // La bahía queda libre y recibe otro vehículo
        OrdenServicio orden2 = otraOrden("XYZ987", "OS-2026-0002");
        orden2.asignarBahia(bahia);

        // Cerrar otra vez la primera no cambia nada ni libera la bahía del segundo vehículo
        orden.cerrar(jefe);
        assertEquals(EstadoOrden.CERRADA, orden.getEstado());
        assertEquals(EstadoBahia.OCUPADA, bahia.getEstado());
        assertSame(orden2, bahia.getOrdenActual());
    }

    // =====================================================================
    // SPRINT 3 · RN-02: presupuesto atómico y cálculo de costos
    // =====================================================================

    @Test
    void T06_el_subtotal_suma_mano_de_obra_y_repuestos() {
        hastaEnReparacion(orden);
        // 2,5 h × 40.000 = 100.000,00   +   2 × 85.000,50 = 170.001,00
        assertEquals(new BigDecimal("270001.00"), orden.getSubtotal());
        assertEquals(2, orden.getDetalles().size());
        assertEquals(new BigDecimal("100000.00"), orden.getDetalles().get(0).subtotal());
        assertEquals(new BigDecimal("170001.00"), orden.getDetalles().get(1).subtotal());
    }

    @Test
    void T07_el_IVA_es_el_19_por_ciento_con_redondeo_HALF_UP_a_2_decimales() {
        hastaEnReparacion(orden);
        // 270.001,00 × 0,19 = 51.300,19
        assertEquals(new BigDecimal("51300.19"), orden.getIva());
        assertEquals(new BigDecimal("321301.19"), orden.getTotal());

        // Caso de redondeo: 0,50 × 0,19 = 0,095 → 0,10 (HALF_UP)
        OrdenServicio o2 = otraOrden("XYZ987", "OS-2026-0002");
        o2.asignarBahia(new BahiaTaller("B02", "Bahía 2"));
        o2.iniciarDiagnostico(mecanico);
        o2.agregarDetalles(List.of(linea("1", "0.50")), mecanico);
        assertEquals(new BigDecimal("0.50"), o2.getSubtotal());
        assertEquals(new BigDecimal("0.10"), o2.getIva());
        assertEquals(new BigDecimal("0.60"), o2.getTotal());
    }

    @Test
    void T08_los_montos_usan_BigDecimal_con_escala_2_sin_errores_de_punto_flotante() {
        orden.asignarBahia(bahia);
        orden.iniciarDiagnostico(mecanico);
        orden.agregarDetalles(List.of(linea("1", "0.10"), linea("1", "0.10"), linea("1", "0.10")), mecanico);
        assertEquals(new BigDecimal("0.30"), orden.getSubtotal());   // con double daría 0.30000000000000004
        assertEquals(2, orden.getSubtotal().scale());
        assertEquals(2, orden.getIva().scale());
        assertEquals(2, orden.getTotal().scale());
        assertEquals(new BigDecimal("0.36"), orden.getTotal());      // 0,30 + 0,06 (0,057 → 0,06)
    }

    @Test
    void T09_el_presupuesto_es_atomico_si_una_linea_es_invalida_no_se_guarda_ninguna() {
        orden.asignarBahia(bahia);
        orden.iniciarDiagnostico(mecanico);

        // buenas + una con cantidad cero
        assertThrows(ReglaNegocioException.class, () -> orden.agregarDetalles(
                List.of(linea("2", "1000"), linea("0", "500")), mecanico));
        assertEquals(0, orden.getDetalles().size());
        assertEquals(new BigDecimal("0.00"), orden.getTotal());

        // buenas + una con precio negativo
        assertThrows(ReglaNegocioException.class, () -> orden.agregarDetalles(
                List.of(linea("2", "1000"), linea("1", "-1")), mecanico));
        assertEquals(0, orden.getDetalles().size());

        // buenas + una con precio cero (una línea gratis no tiene sentido en un presupuesto)
        assertThrows(ReglaNegocioException.class, () -> orden.agregarDetalles(
                List.of(linea("2", "1000"), linea("1", "0")), mecanico));
        assertEquals(0, orden.getDetalles().size());

        // y un conjunto totalmente válido sí se guarda completo
        orden.agregarDetalles(List.of(linea("2", "1000"), linea("1", "500")), mecanico);
        assertEquals(2, orden.getDetalles().size());
        assertEquals(new BigDecimal("2500.00"), orden.getSubtotal());
    }

    @Test
    void T10_no_se_puede_modificar_el_presupuesto_de_una_orden_CERRADA() {
        cerrada(orden);
        BigDecimal total = orden.getTotal();

        assertThrows(ReglaNegocioException.class, () -> orden.agregarDetalles(List.of(linea("1", "100")), mecanico));
        DetalleReparacion primera = orden.getDetalles().get(0);
        assertThrows(ReglaNegocioException.class, () -> orden.anularDetalle(primera, jefe, "Error de digitación"));
        assertEquals(total, orden.getTotal());
        assertFalse(primera.isAnulado());
    }

    // =====================================================================
    // SPRINT 2 · RN-03: evidencias inmutables y matriz de autorización
    // =====================================================================

    @Test
    void T11_la_matriz_permite_cada_tipo_de_evidencia_solo_a_su_rol() {
        orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.INGRESO, "a.jpg", null, asesor);
        orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.DIAGNOSTICO, "b.jpg", null, mecanico);
        orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.REPARACION, "c.jpg", null, mecanico);
        orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.ENTREGA, "d.jpg", null, patio);
        assertEquals(4, orden.getEvidencias().size());
        assertTrue(orden.tieneEvidenciaDeIngreso());
    }

    @Test
    void T12_un_rol_no_autorizado_no_puede_registrar_la_evidencia() {
        assertThrows(ReglaNegocioException.class,
                () -> orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.INGRESO, "a.jpg", null, mecanico));
        assertThrows(ReglaNegocioException.class,
                () -> orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.DIAGNOSTICO, "a.jpg", null, asesor));
        assertThrows(ReglaNegocioException.class,
                () -> orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.REPARACION, "a.jpg", null, patio));
        assertThrows(ReglaNegocioException.class,
                () -> orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.ENTREGA, "a.jpg", null, jefe));
        assertEquals(0, orden.getEvidencias().size());
    }

    @Test
    void T13_cada_evidencia_recibe_un_codigo_unico_que_no_se_repite() {
        String codigo = EvidenciaFotografica.generarCodigo(123);
        assertEquals("EVD-" + java.time.Year.now().getValue() + "-000123", codigo);

        orden.agregarEvidencia(codigo, TipoEvidencia.INGRESO, "a.jpg", null, asesor);
        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> orden.agregarEvidencia(codigo, TipoEvidencia.INGRESO, "b.jpg", null, asesor));
        assertTrue(ex.getMessage().contains(codigo));
        assertEquals(1, orden.getEvidencias().size());
    }

    @Test
    void T14_una_evidencia_guardada_no_se_modifica_ni_se_elimina() {
        fotoDeIngreso(orden);
        // La lista que expone la orden no se puede alterar
        assertThrows(UnsupportedOperationException.class, () -> orden.getEvidencias().clear());
        assertThrows(UnsupportedOperationException.class, () -> orden.getEvidencias().remove(0));

        // La entidad no ofrece ningún método para modificarla o borrarla
        for (Method m : EvidenciaFotografica.class.getMethods()) {
            String n = m.getName().toLowerCase();
            assertFalse(n.startsWith("set") || n.contains("eliminar") || n.contains("borrar")
                    || n.contains("modificar") || n.contains("anular"), "método prohibido: " + m.getName());
        }

        // Con la orden CERRADA ya no se aceptan evidencias nuevas
        cerrada(orden);
        assertThrows(ReglaNegocioException.class,
                () -> orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.ENTREGA, "z.jpg", null, patio));
    }

    // =====================================================================
    // SPRINT 2 · RN-04: foto de ingreso y traslados
    // =====================================================================

    @Test
    void T15_sin_evidencia_de_INGRESO_no_se_puede_pasar_a_EN_REPARACION() {
        orden.iniciarDiagnostico();
        // Una evidencia de otro tipo no reemplaza a la de ingreso
        orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.DIAGNOSTICO, "d.jpg", null, mecanico);

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () -> orden.iniciarReparacion());
        assertTrue(ex.getMessage().contains("INGRESO"));
        assertEquals(EstadoOrden.EN_DIAGNOSTICO, orden.getEstado());
    }

    @Test
    void T16_con_al_menos_una_evidencia_de_INGRESO_si_se_pasa_a_EN_REPARACION() {
        fotoDeIngreso(orden);
        orden.iniciarDiagnostico();
        orden.iniciarReparacion();
        assertEquals(EstadoOrden.EN_REPARACION, orden.getEstado());
    }

    @Test
    void T17_un_traslado_registra_origen_destino_usuario_fecha_y_hora() {
        BahiaTaller b2 = new BahiaTaller("B02", "Bahía 2");
        orden.asignarBahia(bahia, patio);

        TrasladoBahia t = orden.trasladarA(b2, patio);

        assertSame(bahia, t.getOrigen());
        assertSame(b2, t.getDestino());
        assertSame(patio, t.getRealizadoPor());
        assertNotNull(t.getFechaHora());
        assertSame(orden, t.getOrden());
        assertEquals(1, orden.getTraslados().size());
        // Origen liberada, destino ocupada, la orden sigue al vehículo
        assertEquals(EstadoBahia.DISPONIBLE, bahia.getEstado());
        assertEquals(EstadoBahia.OCUPADA, b2.getEstado());
        assertSame(b2, orden.getBahia());
        assertSame(orden, b2.getOrdenActual());
    }

    @Test
    void T18_un_traslado_invalido_se_rechaza_y_no_cambia_nada() {
        BahiaTaller ocupada = new BahiaTaller("B02", "Bahía 2");
        OrdenServicio orden2 = otraOrden("XYZ987", "OS-2026-0002");
        orden2.asignarBahia(ocupada);
        BahiaTaller mantenimiento = new BahiaTaller("B03", "Bahía 3");
        mantenimiento.ponerEnMantenimiento();

        // Sin bahía asignada todavía
        assertThrows(ReglaNegocioException.class, () -> orden.trasladarA(ocupada, patio));

        orden.asignarBahia(bahia, patio);
        assertThrows(ReglaNegocioException.class, () -> orden.trasladarA(ocupada, patio));       // destino ocupada
        assertThrows(ReglaNegocioException.class, () -> orden.trasladarA(mantenimiento, patio)); // en mantenimiento
        assertThrows(ReglaNegocioException.class, () -> orden.trasladarA(bahia, patio));         // misma bahía
        assertThrows(ReglaNegocioException.class, () -> orden.trasladarA(new BahiaTaller("B04", "Bahía 4"), mecanico)); // rol

        assertSame(bahia, orden.getBahia());
        assertEquals(EstadoBahia.OCUPADA, bahia.getEstado());
        assertEquals(0, orden.getTraslados().size());
    }

    // =====================================================================
    // SPRINT 3 · RN-05: cierre estricto y autorización de entrega
    // =====================================================================

    @Test
    void T19_cerrar_exige_LISTA_ENTREGA_y_la_aprobacion_del_jefe() {
        hastaEnReparacion(orden);
        // En reparación todavía no se puede cerrar
        assertThrows(ReglaNegocioException.class, () -> orden.cerrar(jefe));

        orden.marcarListaEntrega(mecanico);
        // En LISTA_ENTREGA pero sin aprobación del jefe
        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () -> orden.cerrar(jefe));
        assertTrue(ex.getMessage().contains("aprobar"));
        assertEquals(EstadoOrden.LISTA_ENTREGA, orden.getEstado());

        orden.aprobar(jefe);
        orden.cerrar(jefe);
        assertEquals(EstadoOrden.CERRADA, orden.getEstado());
        assertSame(jefe, orden.getCerradaPor());
        assertNotNull(orden.getFechaCierre());
    }

    @Test
    void T20_al_cerrar_se_genera_el_acta_con_quien_autorizo_quien_recibe_y_cuando() {
        entregaRegistrada(orden);
        BahiaTaller suya = orden.getBahia();

        ActaEntrega acta = orden.cerrarConActa(jefe, "Cliente conforme");

        assertSame(acta, orden.getActa());
        assertSame(jefe, acta.getAutorizadaPor());
        assertEquals("Carlos Pérez", acta.getEntregadaA());
        assertNotNull(acta.getFechaHora());
        assertSame(orden, acta.getOrden());
        assertEquals("Cliente conforme", acta.getObservaciones());
        assertEquals(EstadoOrden.CERRADA, orden.getEstado());
        assertEquals(EstadoBahia.DISPONIBLE, suya.getEstado());   // la bahía se libera al cerrar
    }

    @Test
    void T21_solo_puede_existir_un_acta_por_orden() {
        entregaRegistrada(orden);
        ActaEntrega primera = orden.cerrarConActa(jefe, null);

        // Cerrar otra vez devuelve la misma acta (idempotente)
        assertSame(primera, orden.cerrarConActa(jefe, "otra vez"));
        // Generar una segunda acta a mano se rechaza
        assertThrows(ReglaNegocioException.class, () -> ActaEntrega.generar(orden, jefe, "Otra persona"));
        assertSame(primera, orden.getActa());
        assertEquals("Carlos Pérez", orden.getActa().getEntregadaA());
    }

    @Test
    void T22_quien_repara_no_cierra_y_la_orden_cerrada_queda_de_solo_lectura() {
        aprobada(orden);
        // El mecánico que reparó, el asesor y el patio no pueden cerrar
        assertThrows(ReglaNegocioException.class, () -> orden.cerrar(mecanico));
        assertThrows(ReglaNegocioException.class, () -> orden.cerrar(asesor));
        assertThrows(ReglaNegocioException.class, () -> orden.cerrar(patio));
        assertEquals(EstadoOrden.LISTA_ENTREGA, orden.getEstado());

        orden.cerrar(jefe);
        // Solo lectura: nada se puede agregar ni cambiar
        assertThrows(ReglaNegocioException.class,
                () -> orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.ENTREGA, "x.jpg", null, patio));
        assertThrows(ReglaNegocioException.class, () -> orden.agregarDetalles(List.of(linea("1", "1")), mecanico));
        assertThrows(ReglaNegocioException.class, () -> orden.asignarBahia(new BahiaTaller("B07", "Bahía 7")));
        assertThrows(ReglaNegocioException.class, () -> orden.aprobar(jefe));
    }

    // =====================================================================
    // Reglas de apoyo (aprobación, anulación, entrega, HU-03 a HU-11)
    // =====================================================================

    @Test
    void aprobacion_requisitos_y_rol() {
        hastaEnReparacion(orden);
        assertThrows(ReglaNegocioException.class, () -> orden.aprobar(mecanico));
        assertThrows(ReglaNegocioException.class, () -> orden.aprobar(admin));
        assertFalse(orden.estaAprobada());

        // sin diagnostico/presupuesto o fuera de estado no se aprueba
        OrdenServicio o2 = otraOrden("XYZ987", "OS-2026-0002");
        o2.asignarBahia(new BahiaTaller("B02", "Bahía 2"));
        o2.iniciarDiagnostico(mecanico);
        assertThrows(ReglaNegocioException.class, () -> o2.aprobar(jefe));

        orden.aprobar(jefe);
        assertTrue(orden.estaAprobada());
        assertSame(jefe, orden.getAprobadoPor());
        orden.aprobar(jefe); // idempotente
    }

    @Test
    void anular_una_linea_exige_jefe_o_admin_y_motivo_y_pide_nueva_aprobacion() {
        aprobada(orden);
        DetalleReparacion repuesto = orden.getDetalles().get(1);
        assertTrue(orden.estaAprobada());

        assertThrows(ReglaNegocioException.class, () -> orden.anularDetalle(repuesto, mecanico, "x"));
        assertThrows(ReglaNegocioException.class, () -> orden.anularDetalle(repuesto, asesor, "x"));
        assertThrows(ReglaNegocioException.class, () -> orden.anularDetalle(repuesto, jefe, "  "));   // sin motivo
        assertFalse(repuesto.isAnulado());

        orden.anularDetalle(repuesto, admin, "Repuesto cotizado por error");
        assertTrue(repuesto.isAnulado());
        assertSame(admin, repuesto.getAutorizadoPor());
        assertEquals("Repuesto cotizado por error", repuesto.getMotivoAnulacion());
        // El presupuesto se recalcula sin la línea anulada: 100.000 + IVA 19.000
        assertEquals(new BigDecimal("100000.00"), orden.getSubtotal());
        assertEquals(new BigDecimal("19000.00"), orden.getIva());
        assertEquals(new BigDecimal("119000.00"), orden.getTotal());
        // y exige una nueva aprobación
        assertFalse(orden.estaAprobada());
        assertThrows(ReglaNegocioException.class, () -> orden.cerrar(jefe));
    }

    @Test
    void los_registros_tecnicos_no_se_eliminan() {
        aprobada(orden);
        DetalleReparacion d = orden.getDetalles().get(0);
        assertThrows(ReglaNegocioException.class, () -> d.eliminarPor(jefe));
        assertThrows(ReglaNegocioException.class, () -> d.eliminarPor(admin));
        assertThrows(UnsupportedOperationException.class, () -> orden.getDetalles().clear());
    }

    @Test
    void marcar_lista_para_entrega_exige_ser_el_mecanico_de_la_orden_y_tener_presupuesto() {
        fotoDeIngreso(orden);
        orden.asignarBahia(bahia, patio);
        orden.iniciarDiagnostico(mecanico);
        orden.registrarDiagnostico("Falla", mecanico);
        orden.iniciarReparacion();
        // sin presupuesto no se puede
        assertThrows(ReglaNegocioException.class, () -> orden.marcarListaEntrega(mecanico));
        orden.agregarDetalles(lineas(), mecanico);
        Usuario otro = Usuario.crear("mec2", "$2a$hash", "Otro Mecánico", null, Rol.MECANICO);
        assertThrows(ReglaNegocioException.class, () -> orden.marcarListaEntrega(otro));
        orden.marcarListaEntrega(mecanico);
        assertEquals(EstadoOrden.LISTA_ENTREGA, orden.getEstado());
    }

    @Test
    void la_entrega_exige_aprobacion_foto_de_entrega_y_rol_de_patio() {
        hastaListaEntrega(orden);
        // sin aprobación del jefe no se entrega
        assertThrows(ReglaNegocioException.class, () -> orden.registrarEntrega("Carlos", patio));
        orden.aprobar(jefe);
        // sin foto de ENTREGA no se registra
        assertThrows(ReglaNegocioException.class, () -> orden.registrarEntrega("Carlos", patio));
        orden.agregarEvidencia(codigoEvidencia(), TipoEvidencia.ENTREGA, "e.jpg", null, patio);
        // rol equivocado, nombre vacío
        assertThrows(ReglaNegocioException.class, () -> orden.registrarEntrega("Carlos", mecanico));
        assertThrows(ReglaNegocioException.class, () -> orden.registrarEntrega("  ", patio));
        orden.registrarEntrega("Carlos", patio);
        assertTrue(orden.tieneEntregaRegistrada());
        assertThrows(ReglaNegocioException.class, () -> orden.registrarEntrega("Otro", patio));  // ya registrada
    }

    @Test
    void cerrar_con_acta_exige_que_patio_haya_registrado_la_entrega() {
        aprobada(orden);
        assertThrows(ReglaNegocioException.class, () -> orden.cerrarConActa(jefe, null));
        assertEquals(EstadoOrden.LISTA_ENTREGA, orden.getEstado());
        assertNull(orden.getActa());
    }

    @Test
    void el_historial_registra_quien_hizo_cada_cosa() {
        entregaRegistrada(orden);
        orden.cerrarConActa(jefe, null);
        assertTrue(orden.getEventos().size() >= 12);
        assertEquals("Orden registrada (Reparación mecánica)", orden.getEventos().get(0).getAccion());
        assertSame(asesor, orden.getEventos().get(0).getUsuario());
        assertTrue(orden.getEventos().stream().anyMatch(e -> e.getAccion().startsWith("Acta de entrega")));
        assertThrows(UnsupportedOperationException.class, () -> orden.getEventos().clear());
    }

    @Test
    void solo_el_encargado_de_patio_asigna_bahias() {
        assertThrows(ReglaNegocioException.class, () -> orden.asignarBahia(bahia, asesor));
        assertThrows(ReglaNegocioException.class, () -> orden.asignarBahia(bahia, mecanico));
        assertNull(orden.getBahia());
        orden.asignarBahia(bahia, patio);
        assertSame(bahia, orden.getBahia());
        // y una orden con bahía no se reasigna: se traslada
        assertThrows(ReglaNegocioException.class, () -> orden.asignarBahia(new BahiaTaller("B02", "Bahía 2"), patio));
    }

    @Test
    void el_mecanico_inicia_el_diagnostico_solo_con_bahia_y_lo_registra_solo_quien_tomo_la_orden() {
        // sin bahía no puede empezar
        assertThrows(ReglaNegocioException.class, () -> orden.iniciarDiagnostico(mecanico));
        orden.asignarBahia(bahia, patio);
        // un rol que no es mecánico no puede
        assertThrows(ReglaNegocioException.class, () -> orden.iniciarDiagnostico(asesor));

        orden.iniciarDiagnostico(mecanico);
        assertEquals(EstadoOrden.EN_DIAGNOSTICO, orden.getEstado());
        assertSame(mecanico, orden.getMecanico());

        // otro mecánico no puede registrar el diagnóstico
        Usuario otroMecanico = Usuario.crear("mec2", "$2a$hash", "Otro Mecánico", null, Rol.MECANICO);
        assertThrows(ReglaNegocioException.class, () -> orden.registrarDiagnostico("Pastillas gastadas", otroMecanico));
        assertThrows(ReglaNegocioException.class, () -> orden.registrarDiagnostico("  ", mecanico));

        orden.registrarDiagnostico("  Pastillas gastadas  ", mecanico);
        assertEquals("Pastillas gastadas", orden.getDiagnostico());
    }

    @Test
    void solo_el_encargado_de_patio_pone_y_quita_el_mantenimiento_de_una_bahia() {
        assertThrows(ReglaNegocioException.class, () -> bahia.ponerEnMantenimiento(mecanico));
        assertThrows(ReglaNegocioException.class, () -> bahia.ponerEnMantenimiento(jefe));
        assertTrue(bahia.estaDisponible());

        bahia.ponerEnMantenimiento(patio);
        assertEquals(EstadoBahia.MANTENIMIENTO, bahia.getEstado());
        // en mantenimiento no recibe vehículos
        assertThrows(ReglaNegocioException.class, () -> orden.asignarBahia(bahia, patio));
        // otro rol no la habilita
        assertThrows(ReglaNegocioException.class, () -> bahia.habilitar(asesor));
        assertEquals(EstadoBahia.MANTENIMIENTO, bahia.getEstado());

        bahia.habilitar(patio);
        assertEquals(EstadoBahia.DISPONIBLE, bahia.getEstado());
        orden.asignarBahia(bahia, patio);   // ya la puede usar
        // una bahía ocupada no se manda a mantenimiento
        assertThrows(ReglaNegocioException.class, () -> bahia.ponerEnMantenimiento(patio));
    }

    @Test
    void solo_puede_haber_una_orden_abierta_por_vehiculo() {
        assertTrue(vehiculo.tieneOrdenAbierta());
        assertThrows(ReglaNegocioException.class, () -> vehiculo.abrirOrden("OS-2026-0009", "Otra", null,
                TipoServicio.DIAGNOSTICO_GENERAL, asesor));

        cerrada(orden);
        assertFalse(vehiculo.tieneOrdenAbierta());
        assertNotNull(vehiculo.abrirOrden("OS-2026-0010", "Nueva visita", null,
                TipoServicio.MANTENIMIENTO_PREVENTIVO, asesor));
    }

    @Test
    void solo_un_asesor_de_servicio_activo_registra_ordenes() {
        Vehiculo otro = Vehiculo.registrar("XYZ987", "Renault", "Logan", 2020, null, "Luisa Gómez", null);
        assertThrows(ReglaNegocioException.class, () -> otro.abrirOrden("OS-1", "T", null,
                TipoServicio.DIAGNOSTICO_GENERAL, jefe));
        Usuario inactivo = Usuario.crear("as2", "$2a$hash", "Otro Asesor", null, Rol.ASESOR_SERVICIO);
        inactivo.desactivar();
        assertThrows(ReglaNegocioException.class, () -> otro.abrirOrden("OS-1", "T", null,
                TipoServicio.DIAGNOSTICO_GENERAL, inactivo));
    }

    @Test
    void la_placa_se_normaliza_y_se_valida() {
        assertEquals("ABC123", vehiculo.getPlaca());
        assertThrows(ReglaNegocioException.class,
                () -> Vehiculo.registrar("A1", "Mazda", "3", 2020, null, "Pepe", null));
    }

    @Test
    void un_usuario_no_puede_desactivarse_a_si_mismo_pero_si_a_otro() {
        assertThrows(ReglaNegocioException.class, () -> admin.desactivarPor("admin"));
        assertTrue(admin.isActivo());
        asesor.desactivarPor("admin");
        assertFalse(asesor.isActivo());
    }
}
