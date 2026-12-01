package com.uts.taller.controller;

import com.uts.taller.domain.DetalleReparacion;
import com.uts.taller.domain.OrdenServicio;
import com.uts.taller.domain.ReglaNegocioException;
import com.uts.taller.repository.OrdenServicioRepository;
import com.uts.taller.repository.UsuarioRepository;
import java.security.Principal;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU-17 y HU-18: historial de cada orden y anulación de líneas del presupuesto (jefe de taller y admin). */
@Controller
@RequestMapping("/auditoria")
public class AuditoriaController {

    private final OrdenServicioRepository ordenes;
    private final UsuarioRepository usuarios;

    public AuditoriaController(OrdenServicioRepository ordenes, UsuarioRepository usuarios) {
        this.ordenes = ordenes;
        this.usuarios = usuarios;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("ordenes", ordenes.findAll(Sort.by(Sort.Direction.DESC, "fechaIngreso")));
        return "auditoria/listar";
    }

    @GetMapping("/{id:\\d+}")
    public String historial(@PathVariable Long id, Model model) {
        model.addAttribute("orden", cargar(id));
        return "auditoria/historial";
    }

    @PostMapping("/{id}/detalles/{detalleId}/anular")
    public String anular(@PathVariable Long id, @PathVariable Long detalleId,
                         @RequestParam String motivo, Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = cargar(id);
        DetalleReparacion detalle = orden.getDetalles().stream()
                .filter(d -> detalleId.equals(d.getId())).findFirst()
                .orElseThrow(() -> new ReglaNegocioException("La línea no pertenece a esta orden."));
        var usuario = usuarios.findByUsername(principal.getName())
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado."));
        orden.anularDetalle(detalle, usuario, motivo);
        ordenes.save(orden);
        ra.addFlashAttribute("ok", "Línea anulada. El presupuesto se recalculó y requiere nueva aprobación.");
        return "redirect:/auditoria/" + id;
    }

    private OrdenServicio cargar(Long id) {
        return ordenes.findById(id).orElseThrow(() -> new ReglaNegocioException("Orden no encontrada."));
    }
}
