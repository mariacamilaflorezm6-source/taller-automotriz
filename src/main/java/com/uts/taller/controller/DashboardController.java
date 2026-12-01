package com.uts.taller.controller;

import com.uts.taller.domain.EstadoBahia;
import com.uts.taller.domain.EstadoOrden;
import com.uts.taller.domain.OrdenServicio;
import com.uts.taller.domain.Rol;
import com.uts.taller.domain.Usuario;
import com.uts.taller.repository.BahiaTallerRepository;
import com.uts.taller.repository.OrdenServicioRepository;
import com.uts.taller.repository.UsuarioRepository;
import com.uts.taller.repository.VehiculoRepository;
import java.security.Principal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Panel de control: cifras, pendientes del rol y últimas órdenes. */
@Controller
public class DashboardController {

    /** Tarea pendiente para el usuario: la orden y qué le toca hacer. */
    public static class Pendiente {
        private final OrdenServicio orden;
        private final String accion;

        Pendiente(OrdenServicio orden, String accion) {
            this.orden = orden;
            this.accion = accion;
        }

        public OrdenServicio getOrden() { return orden; }
        public String getAccion() { return accion; }
    }

    private final VehiculoRepository vehiculos;
    private final OrdenServicioRepository ordenes;
    private final BahiaTallerRepository bahias;
    private final UsuarioRepository usuarios;

    public DashboardController(VehiculoRepository vehiculos, OrdenServicioRepository ordenes,
                               BahiaTallerRepository bahias, UsuarioRepository usuarios) {
        this.vehiculos = vehiculos;
        this.ordenes = ordenes;
        this.bahias = bahias;
        this.usuarios = usuarios;
    }

    @GetMapping("/inicio")
    public String index(Model model, Principal principal) {
        model.addAttribute("totalVehiculos", vehiculos.count());
        model.addAttribute("ordenesAbiertas", ordenes.countByEstadoNot(EstadoOrden.CERRADA));
        model.addAttribute("bahiasDisponibles", bahias.countByEstado(EstadoBahia.DISPONIBLE));
        model.addAttribute("bahiasTotal", bahias.count());
        model.addAttribute("listasEntrega", ordenes.countByEstado(EstadoOrden.LISTA_ENTREGA));
        model.addAttribute("cerradas", ordenes.countByEstado(EstadoOrden.CERRADA));
        model.addAttribute("usuariosActivos", usuarios.count());

        Map<String, Long> porEstado = new LinkedHashMap<>();
        for (EstadoOrden e : EstadoOrden.values()) {
            porEstado.put(e.name(), ordenes.countByEstado(e));
        }
        model.addAttribute("estados", EstadoOrden.values());
        model.addAttribute("porEstado", porEstado);
        model.addAttribute("totalOrdenes", Math.max(1L, ordenes.count()));

        List<OrdenServicio> todas = ordenes.findAllByOrderByFechaIngresoDesc();
        model.addAttribute("ultimas", todas.stream().limit(6).toList());

        Usuario yo = usuarios.findByUsername(principal.getName()).orElse(null);
        model.addAttribute("pendientes", yo == null ? List.<Pendiente>of() : pendientesDe(yo, todas));
        return "index";
    }

    /** Qué le toca hacer a cada rol según el estado actual de las órdenes. */
    private List<Pendiente> pendientesDe(Usuario yo, List<OrdenServicio> todas) {
        List<Pendiente> lista = new ArrayList<>();
        Rol rol = yo.getRol();
        for (OrdenServicio o : todas) {
            if (o.getEstado() == EstadoOrden.CERRADA) {
                continue;
            }
            switch (rol) {
                case ASESOR_SERVICIO -> {
                    if (!o.tieneEvidenciaDeIngreso()) {
                        lista.add(new Pendiente(o, "Subir la foto de ingreso"));
                    }
                }
                case ENCARGADO_PATIO -> {
                    if (o.getBahia() == null) {
                        lista.add(new Pendiente(o, "Asignar bahía"));
                    } else if (o.getEstado() == EstadoOrden.LISTA_ENTREGA && !o.tieneEntregaRegistrada()) {
                        lista.add(new Pendiente(o, o.estaAprobada()
                                ? "Registrar la entrega al cliente" : "Esperando aprobación del jefe"));
                    }
                }
                case MECANICO -> {
                    if (o.getEstado() == EstadoOrden.ABIERTA && o.getBahia() != null) {
                        lista.add(new Pendiente(o, "Iniciar el diagnóstico"));
                    } else if (o.getMecanico() != null && o.getMecanico().getUsername().equals(yo.getUsername())) {
                        if (o.getEstado() == EstadoOrden.EN_DIAGNOSTICO) {
                            lista.add(new Pendiente(o, "Registrar diagnóstico y presupuesto"));
                        } else if (o.getEstado() == EstadoOrden.EN_REPARACION) {
                            lista.add(new Pendiente(o, "Terminar la reparación y marcar lista"));
                        }
                    }
                }
                case JEFE_TALLER -> {
                    if ((o.getEstado() == EstadoOrden.EN_REPARACION || o.getEstado() == EstadoOrden.LISTA_ENTREGA)
                            && o.tienePresupuesto() && !o.estaAprobada()) {
                        lista.add(new Pendiente(o, "Aprobar diagnóstico y presupuesto"));
                    } else if (o.getEstado() == EstadoOrden.LISTA_ENTREGA && o.estaAprobada()
                            && o.tieneEntregaRegistrada()) {
                        lista.add(new Pendiente(o, "Cerrar la orden y generar el acta"));
                    }
                }
                default -> { }
            }
        }
        return lista;
    }
}
