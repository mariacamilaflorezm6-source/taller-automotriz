package com.uts.taller.controller;

import com.uts.taller.domain.ReglaNegocioException;
import com.uts.taller.domain.Rol;
import com.uts.taller.domain.Usuario;
import com.uts.taller.form.UsuarioForm;
import com.uts.taller.repository.UsuarioRepository;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU-03 y HU-04: solo ADMIN. */
@Controller
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;

    public UsuarioController(UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.encoder = encoder;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("usuarios", usuarios.findAllByOrderByNombreAsc());
        return "usuarios/listar";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("form", new UsuarioForm());
        model.addAttribute("roles", Rol.values());
        return "usuarios/form";
    }

    @PostMapping
    public String crear(@Valid @ModelAttribute("form") UsuarioForm form, BindingResult br,
                        Model model, RedirectAttributes ra) {
        if (!br.hasErrors() && usuarios.existsByUsername(form.getUsername().trim().toLowerCase())) {
            br.rejectValue("username", "duplicado", "Ya existe un usuario con ese nombre");
        }
        if (br.hasErrors()) {
            model.addAttribute("roles", Rol.values());
            return "usuarios/form";
        }
        Usuario u = Usuario.crear(form.getUsername(), encoder.encode(form.getPassword()),
                form.getNombre(), form.getCorreo(), form.getRol());
        usuarios.save(u);
        ra.addFlashAttribute("ok", "Usuario " + u.getUsername() + " creado con el rol " + u.getRol().getEtiqueta() + ".");
        return "redirect:/usuarios";
    }

    @PostMapping("/{id}/desactivar")
    public String desactivar(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        Usuario u = usuarios.findById(id).orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado."));
        u.desactivarPor(principal.getName());
        usuarios.save(u);
        ra.addFlashAttribute("ok", "Cuenta de " + u.getUsername() + " desactivada.");
        return "redirect:/usuarios";
    }

    @PostMapping("/{id}/activar")
    public String activar(@PathVariable Long id, RedirectAttributes ra) {
        Usuario u = usuarios.findById(id).orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado."));
        u.activar();
        usuarios.save(u);
        ra.addFlashAttribute("ok", "Cuenta de " + u.getUsername() + " activada.");
        return "redirect:/usuarios";
    }
}
