package com.uts.taller.controller;

import com.uts.taller.domain.BahiaTaller;
import com.uts.taller.domain.EstadoBahia;
import com.uts.taller.domain.EstadoOrden;
import com.uts.taller.domain.OrdenServicio;
import com.uts.taller.domain.ReglaNegocioException;
import com.uts.taller.domain.Usuario;
import com.uts.taller.repository.BahiaTallerRepository;
import com.uts.taller.repository.OrdenServicioRepository;
import com.uts.taller.repository.TrasladoBahiaRepository;
import com.uts.taller.repository.UsuarioRepository;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU-07 (estado de bahías), HU-09 (asignación) y HU-10 (traslados). */
@Controller
@RequestMapping("/patio")
public class PatioController {

    private final BahiaTallerRepository bahias;
    private final OrdenServicioRepository ordenes;
    private final TrasladoBahiaRepository traslados;
    private final UsuarioRepository usuarios;

    public PatioController(BahiaTallerRepository bahias, OrdenServicioRepository ordenes,
                           TrasladoBahiaRepository traslados, UsuarioRepository usuarios) {
        this.bahias = bahias;
        this.ordenes = ordenes;
        this.traslados = traslados;
        this.usuarios = usuarios;
    }

    @GetMapping
    public String bahias(Model model) {
        model.addAttribute("bahias", bahias.findAllByOrderByCodigoAsc());
        model.addAttribute("disponibles", bahias.findByEstadoOrderByCodigoAsc(EstadoBahia.DISPONIBLE));
        model.addAttribute("sinBahia", ordenes.findByBahiaIsNullAndEstadoNotOrderByFechaIngresoAsc(EstadoOrden.CERRADA));
        model.addAttribute("traslados", traslados.findTop10ByOrderByFechaHoraDesc());
        model.addAttribute("listos", ordenes.findByEstadoOrderByFechaIngresoAsc(EstadoOrden.LISTA_ENTREGA));
        return "patio/bahias";
    }

    @PostMapping("/asignar")
    public String asignar(@RequestParam Long ordenId, @RequestParam Long bahiaId,
                          Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = orden(ordenId);
        BahiaTaller bahia = bahia(bahiaId);
        orden.asignarBahia(bahia, usuario(principal));
        ordenes.save(orden);
        bahias.save(bahia);
        ra.addFlashAttribute("ok", "Bahía " + bahia.getCodigo() + " asignada a la orden " + orden.getCodigo() + ".");
        return "redirect:/patio";
    }

    @PostMapping("/trasladar")
    public String trasladar(@RequestParam Long ordenId, @RequestParam Long destinoId,
                            Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = orden(ordenId);
        BahiaTaller origen = orden.getBahia();
        BahiaTaller destino = bahia(destinoId);
        orden.trasladarA(destino, usuario(principal));
        ordenes.save(orden);
        bahias.save(destino);
        if (origen != null) {
            bahias.save(origen);
        }
        ra.addFlashAttribute("ok", "Traslado registrado: " + (origen != null ? origen.getCodigo() : "—")
                + " → " + destino.getCodigo() + " (orden " + orden.getCodigo() + ").");
        return "redirect:/patio";
    }

    /** HU-20: el encargado de patio registra a quién se entrega el vehículo (la foto de ENTREGA se sube antes). */
    @PostMapping("/entregar")
    public String entregar(@RequestParam Long ordenId, @RequestParam String recibidoPor,
                           Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = orden(ordenId);
        orden.registrarEntrega(recibidoPor, usuario(principal));
        ordenes.save(orden);
        ra.addFlashAttribute("ok", "Entrega de la orden " + orden.getCodigo()
                + " registrada. El jefe de taller puede cerrarla.");
        return "redirect:/patio";
    }

    /** El encargado de patio manda una bahía libre a mantenimiento. */
    @PostMapping("/bahias/{id}/mantenimiento")
    public String mantenimiento(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        BahiaTaller bahia = bahia(id);
        bahia.ponerEnMantenimiento(usuario(principal));
        bahias.save(bahia);
        ra.addFlashAttribute("ok", "La bahía " + bahia.getCodigo() + " quedó en mantenimiento.");
        return "redirect:/patio";
    }

    /** El encargado de patio vuelve a dejar disponible una bahía en mantenimiento. */
    @PostMapping("/bahias/{id}/habilitar")
    public String habilitar(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        BahiaTaller bahia = bahia(id);
        bahia.habilitar(usuario(principal));
        bahias.save(bahia);
        ra.addFlashAttribute("ok", "La bahía " + bahia.getCodigo() + " quedó disponible.");
        return "redirect:/patio";
    }

    private OrdenServicio orden(Long id) {
        return ordenes.findById(id).orElseThrow(() -> new ReglaNegocioException("Orden no encontrada."));
    }

    private BahiaTaller bahia(Long id) {
        return bahias.findById(id).orElseThrow(() -> new ReglaNegocioException("Bahía no encontrada."));
    }

    private Usuario usuario(Principal principal) {
        return usuarios.findByUsername(principal.getName())
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado."));
    }
}
