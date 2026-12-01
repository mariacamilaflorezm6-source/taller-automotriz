package com.uts.taller.harness;

import static org.junit.jupiter.api.Assertions.*;

import com.uts.taller.domain.*;
import com.uts.taller.repository.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Pruebas de persistencia JPA sobre H2 en memoria (parte del arnés SDD, sección 13):
 * escala de los importes, unicidad de los códigos y relación 1..1 del acta.
 */
@ActiveProfiles("dev")
@DataJpaTest
class SDDPersistenciaTest {

    @Autowired private TestEntityManager em;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private VehiculoRepository vehiculos;
    @Autowired private BahiaTallerRepository bahias;
    @Autowired private OrdenServicioRepository ordenes;
    @Autowired private ActaEntregaRepository actas;

    private Usuario asesor, mecanico, patio, jefe;

    @BeforeEach
    void usuarios() {
        asesor = usuarios.save(Usuario.crear("asesor", "$2a$hash", "Andrés Asesor", null, Rol.ASESOR_SERVICIO));
        mecanico = usuarios.save(Usuario.crear("mecanico", "$2a$hash", "Mario Mecánico", null, Rol.MECANICO));
        patio = usuarios.save(Usuario.crear("patio", "$2a$hash", "Paula Patio", null, Rol.ENCARGADO_PATIO));
        jefe = usuarios.save(Usuario.crear("jefe", "$2a$hash", "Jorge Jefe", null, Rol.JEFE_TALLER));
    }

    private OrdenServicio nuevaOrden(String placa, String codigoOrden) {
        Vehiculo v = vehiculos.save(Vehiculo.registrar(placa, "Chevrolet", "Spark", 2018, "Rojo", "Carlos Pérez", null));
        return ordenes.save(v.abrirOrden(codigoOrden, "Ruido en frenos", null, TipoServicio.REPARACION_MECANICA, asesor));
    }

    private void llevarHastaListaEntrega(OrdenServicio o, String codigoFoto, String codigoBahia) {
        o.agregarEvidencia(codigoFoto, TipoEvidencia.INGRESO, codigoFoto + ".jpg", null, asesor);
        BahiaTaller b = bahias.save(new BahiaTaller(codigoBahia, "Bahía " + codigoBahia));
        o.asignarBahia(b, patio);
        o.iniciarDiagnostico(mecanico);
        o.registrarDiagnostico("Pastillas gastadas", mecanico);
        o.agregarDetalles(List.of(
                new LineaPresupuesto("Cambio de pastillas", TipoDetalle.MANO_DE_OBRA, new BigDecimal("2.5"), new BigDecimal("40000")),
                new LineaPresupuesto("Pastillas de freno", TipoDetalle.REPUESTO, new BigDecimal("2"), new BigDecimal("85000.50"))),
                mecanico);
        o.iniciarReparacion();
        o.marcarListaEntrega(mecanico);
    }

    @Test
    void P1_los_importes_se_guardan_con_escala_2_y_se_recuperan_exactos() {
        OrdenServicio o = nuevaOrden("ABC123", "OS-2026-0001");
        llevarHastaListaEntrega(o, "EVD-2026-000001", "B01");
        ordenes.saveAndFlush(o);
        em.clear();

        OrdenServicio leida = ordenes.findById(o.getId()).orElseThrow();
        assertEquals(new BigDecimal("270001.00"), leida.getSubtotal());
        assertEquals(new BigDecimal("51300.19"), leida.getIva());
        assertEquals(new BigDecimal("321301.19"), leida.getTotal());
        assertEquals(2, leida.getTotal().scale());
        assertEquals(2, leida.getDetalles().size());
        assertEquals(new BigDecimal("100000.00"), leida.getDetalles().get(0).subtotal());
    }

    @Test
    void P2_el_codigo_de_una_evidencia_no_se_repite_ni_siquiera_entre_ordenes() {
        OrdenServicio o1 = nuevaOrden("ABC123", "OS-2026-0001");
        o1.agregarEvidencia("EVD-2026-000001", TipoEvidencia.INGRESO, "a.jpg", null, asesor);
        ordenes.saveAndFlush(o1);

        OrdenServicio o2 = nuevaOrden("XYZ987", "OS-2026-0002");
        o2.agregarEvidencia("EVD-2026-000001", TipoEvidencia.INGRESO, "b.jpg", null, asesor);
        assertThrows(DataIntegrityViolationException.class, () -> ordenes.saveAndFlush(o2));
    }

    @Test
    void P3_cada_orden_tiene_a_lo_sumo_un_acta_y_la_relacion_1_a_1_se_recupera() {
        OrdenServicio o = nuevaOrden("ABC123", "OS-2026-0001");
        llevarHastaListaEntrega(o, "EVD-2026-000001", "B01");
        o.aprobar(jefe);
        o.agregarEvidencia("EVD-2026-000002", TipoEvidencia.ENTREGA, "e.jpg", null, patio);
        o.registrarEntrega("Carlos Pérez", patio);
        ActaEntrega acta = o.cerrarConActa(jefe, "Conforme");
        actas.save(acta);
        ordenes.saveAndFlush(o);
        em.clear();

        OrdenServicio leida = ordenes.findById(o.getId()).orElseThrow();
        assertNotNull(leida.getActa());
        assertEquals(leida.getId(), leida.getActa().getOrden().getId());
        assertEquals("Carlos Pérez", leida.getActa().getEntregadaA());
        assertEquals(1, actas.count());
        // una segunda acta para la misma orden se rechaza
        assertThrows(ReglaNegocioException.class, () -> ActaEntrega.generar(leida, jefe, "Otra persona"));
        assertEquals(1, actas.count());
    }
}
