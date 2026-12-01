package com.uts.taller.controller;

import com.uts.taller.domain.ActaEntrega;
import com.uts.taller.domain.EstadoOrden;
import com.uts.taller.domain.LineaPresupuesto;
import com.uts.taller.domain.TipoDetalle;
import com.uts.taller.domain.OrdenServicio;
import com.uts.taller.domain.ReglaNegocioException;
import com.uts.taller.domain.TipoServicio;
import com.uts.taller.domain.Usuario;
import com.uts.taller.domain.Vehiculo;
import com.uts.taller.form.OrdenForm;
import com.uts.taller.repository.ActaEntregaRepository;
import com.uts.taller.repository.BahiaTallerRepository;
import com.uts.taller.repository.OrdenServicioRepository;
import com.uts.taller.repository.UsuarioRepository;
import com.uts.taller.repository.VehiculoRepository;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Órdenes: ingreso (HU-06), búsqueda (HU-14), ficha, diagnóstico (HU-11) y paso a reparación (HU-13).
 * Las reglas viven en OrdenServicio / Vehiculo; aquí solo se carga, se invoca y se guarda.
 */
@Controller
@RequestMapping("/ordenes")
public class OrdenController {

    private final OrdenServicioRepository ordenes;
    private final VehiculoRepository vehiculos;
    private final UsuarioRepository usuarios;
    private final ActaEntregaRepository actas;
    private final BahiaTallerRepository bahias;

    public OrdenController(OrdenServicioRepository ordenes, VehiculoRepository vehiculos,
                           UsuarioRepository usuarios, ActaEntregaRepository actas,
                           BahiaTallerRepository bahias) {
        this.ordenes = ordenes;
        this.vehiculos = vehiculos;
        this.usuarios = usuarios;
        this.actas = actas;
        this.bahias = bahias;
    }

    // ---------- listado con búsqueda (HU-14) ----------

    @GetMapping
    public String listar(@RequestParam(required = false) String codigo,
                         @RequestParam(required = false) EstadoOrden estado, Model model) {
        Specification<OrdenServicio> filtro = (raiz, consulta, cb) -> cb.conjunction();
        if (codigo != null && !codigo.isBlank()) {
            String patron = "%" + codigo.trim().toLowerCase() + "%";
            filtro = filtro.and((raiz, consulta, cb) -> cb.like(cb.lower(raiz.get("codigo")), patron));
        }
        if (estado != null) {
            filtro = filtro.and((raiz, consulta, cb) -> cb.equal(raiz.get("estado"), estado));
        }
        model.addAttribute("ordenes", ordenes.findAll(filtro, Sort.by(Sort.Direction.DESC, "fechaIngreso")));
        model.addAttribute("estados", EstadoOrden.values());
        model.addAttribute("codigo", codigo);
        model.addAttribute("estadoSel", estado);
        return "ordenes/listar";
    }

    // ---------- ficha ----------

    @GetMapping("/{id:\\d+}")
    public String ficha(@PathVariable Long id, Model model) {
        model.addAttribute("orden", cargar(id));
        model.addAttribute("estados", EstadoOrden.values());
        model.addAttribute("tiposDetalle", TipoDetalle.values());
        return "ordenes/ficha";
    }

    // ---------- ingreso (HU-06) ----------

    @GetMapping("/nueva")
    public String nueva(@RequestParam(required = false) Long vehiculoId, Model model) {
        OrdenForm form = new OrdenForm();
        form.setVehiculoId(vehiculoId);
        model.addAttribute("form", form);
        cargarCombos(model);
        return "ordenes/nueva";
    }

    @PostMapping("/nueva")
    public String registrar(@Valid @ModelAttribute("form") OrdenForm form, BindingResult br,
                            Model model, Principal principal, RedirectAttributes ra) {
        if (br.hasErrors()) {
            cargarCombos(model);
            return "ordenes/nueva";
        }
        Vehiculo vehiculo = vehiculos.findById(form.getVehiculoId())
                .orElseThrow(() -> new ReglaNegocioException("Vehículo no encontrado."));

        OrdenServicio orden = vehiculo.abrirOrden(OrdenServicio.generarCodigo(ordenes.count() + 1),
                form.getTitulo(), form.getDescripcion(), form.getTipo(), usuario(principal));
        ordenes.save(orden);

        ra.addFlashAttribute("ok", "Orden " + orden.getCodigo() + " registrada en estado "
                + orden.getEstado().getEtiqueta() + ". Agregue ahora la foto de ingreso.");
        return "redirect:/ordenes/" + orden.getId();
    }

    // ---------- operación del mecánico ----------

    @PostMapping("/{id}/diagnostico/iniciar")
    public String iniciarDiagnostico(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = cargar(id);
        orden.iniciarDiagnostico(usuario(principal));
        ordenes.save(orden);
        ra.addFlashAttribute("ok", "Diagnóstico iniciado. La orden pasó a En diagnóstico.");
        return "redirect:/ordenes/" + id;
    }

    @PostMapping("/{id}/diagnostico")
    public String registrarDiagnostico(@PathVariable Long id, @RequestParam String diagnostico,
                                       Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = cargar(id);
        orden.registrarDiagnostico(diagnostico, usuario(principal));
        ordenes.save(orden);
        ra.addFlashAttribute("ok", "Diagnóstico guardado.");
        return "redirect:/ordenes/" + id;
    }

    @PostMapping("/{id}/reparacion/iniciar")
    public String iniciarReparacion(@PathVariable Long id, RedirectAttributes ra) {
        OrdenServicio orden = cargar(id);
        orden.iniciarReparacion();
        ordenes.save(orden);
        ra.addFlashAttribute("ok", "La orden pasó a En reparación.");
        return "redirect:/ordenes/" + id;
    }

    // ---------- presupuesto y lista para entrega (Sprint 3, mecánico) ----------

    /** HU-15: llegan listas paralelas (una por columna del formulario); las filas vacías se ignoran. */
    @PostMapping("/{id}/reparacion/presupuesto")
    public String presupuesto(@PathVariable Long id,
                              @RequestParam(name = "descripcion", required = false) List<String> descripciones,
                              @RequestParam(name = "tipo", required = false) List<String> tipos,
                              @RequestParam(name = "cantidad", required = false) List<String> cantidades,
                              @RequestParam(name = "precio", required = false) List<String> precios,
                              Principal principal, RedirectAttributes ra) {
        List<LineaPresupuesto> lineas = new ArrayList<>();
        int filas = descripciones == null ? 0 : descripciones.size();
        for (int i = 0; i < filas; i++) {
            String desc = descripciones.get(i);
            String cant = valor(cantidades, i);
            String prec = valor(precios, i);
            if ((desc == null || desc.isBlank()) && cant.isBlank() && prec.isBlank()) {
                continue; // fila en blanco
            }
            lineas.add(new LineaPresupuesto(desc, tipoDetalle(valor(tipos, i)),
                    numero(cant, "cantidad", i + 1), numero(prec, "precio", i + 1)));
        }
        OrdenServicio orden = cargar(id);
        orden.agregarDetalles(lineas, usuario(principal));   // atómico: todo o nada
        ordenes.save(orden);
        ra.addFlashAttribute("ok", "Presupuesto guardado: " + lineas.size() + " línea(s). Total con IVA: $ "
                + String.format("%,.2f", orden.getTotal()));
        return "redirect:/ordenes/" + id;
    }

    @PostMapping("/{id}/reparacion/lista-entrega")
    public String listaEntrega(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = cargar(id);
        orden.marcarListaEntrega(usuario(principal));
        ordenes.save(orden);
        ra.addFlashAttribute("ok", "La orden quedó Lista para entrega. Falta la aprobación del jefe de taller.");
        return "redirect:/ordenes/" + id;
    }

    // ---------- jefe de taller: aprobación y cierre ----------

    @PostMapping("/{id}/aprobar")
    public String aprobar(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = cargar(id);
        orden.aprobar(usuario(principal));
        ordenes.save(orden);
        ra.addFlashAttribute("ok", "Diagnóstico y presupuesto aprobados.");
        return "redirect:/ordenes/" + id;
    }

    @GetMapping("/{id}/cierre")
    public String cierre(@PathVariable Long id, Model model) {
        model.addAttribute("orden", cargar(id));
        return "ordenes/cierre";
    }

    /** HU-19: cierra la orden, libera la bahía y genera el acta de entrega. */
    @PostMapping("/{id}/cierre")
    public String cerrar(@PathVariable Long id, @RequestParam(required = false) String observaciones,
                         Principal principal, RedirectAttributes ra) {
        OrdenServicio orden = cargar(id);
        var bahia = orden.getBahia();
        ActaEntrega acta = orden.cerrarConActa(usuario(principal), observaciones);
        if (acta.getId() == null) {
            actas.save(acta);
        }
        ordenes.save(orden);
        if (bahia != null) {
            bahias.save(bahia);
        }
        ra.addFlashAttribute("ok", "Orden " + orden.getCodigo() + " cerrada. Acta de entrega generada y bahía liberada.");
        return "redirect:/ordenes/" + id;
    }

    // ---------- apoyo ----------

    private static String valor(List<String> lista, int i) {
        return (lista == null || i >= lista.size() || lista.get(i) == null) ? "" : lista.get(i).trim();
    }

    private static TipoDetalle tipoDetalle(String texto) {
        try {
            return TipoDetalle.valueOf(texto);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("Seleccione el tipo de cada línea (mano de obra o repuesto).");
        }
    }

    private static BigDecimal numero(String texto, String campo, int fila) {
        try {
            return new BigDecimal(texto.replace(" ", "").replace(",", "."));
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException("Línea " + fila + ": el valor de " + campo + " no es un número válido.");
        }
    }

    private OrdenServicio cargar(Long id) {
        return ordenes.findById(id).orElseThrow(() -> new ReglaNegocioException("Orden no encontrada."));
    }

    private Usuario usuario(Principal principal) {
        return usuarios.findByUsername(principal.getName())
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado."));
    }

    private void cargarCombos(Model model) {
        model.addAttribute("vehiculos", vehiculos.findAllByOrderByPlacaAsc());
        model.addAttribute("tipos", TipoServicio.values());
    }
}
