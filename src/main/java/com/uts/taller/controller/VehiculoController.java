package com.uts.taller.controller;

import com.uts.taller.domain.Vehiculo;
import com.uts.taller.form.VehiculoForm;
import com.uts.taller.repository.VehiculoRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU-05: registro de vehículos. */
@Controller
@RequestMapping("/vehiculos")
public class VehiculoController {

    private final VehiculoRepository vehiculos;

    public VehiculoController(VehiculoRepository vehiculos) {
        this.vehiculos = vehiculos;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("vehiculos", vehiculos.findAllByOrderByPlacaAsc());
        return "vehiculos/listar";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("form", new VehiculoForm());
        return "vehiculos/form";
    }

    @PostMapping
    public String guardar(@Valid @ModelAttribute("form") VehiculoForm form, BindingResult br,
                          RedirectAttributes ra) {
        if (!br.hasErrors() && vehiculos.existsByPlaca(Vehiculo.normalizarPlaca(form.getPlaca()))) {
            br.rejectValue("placa", "duplicada", "Ya existe un vehículo con esa placa");
        }
        if (br.hasErrors()) {
            return "vehiculos/form";
        }
        Vehiculo v = Vehiculo.registrar(form.getPlaca(), form.getMarca(), form.getModelo(), form.getAnio(),
                form.getColor(), form.getPropietario(), form.getTelefono());
        vehiculos.save(v);
        ra.addFlashAttribute("ok", "Vehículo " + v.getPlaca() + " registrado.");
        return "redirect:/vehiculos";
    }
}
