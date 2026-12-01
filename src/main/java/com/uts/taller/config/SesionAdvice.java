package com.uts.taller.config;

import com.uts.taller.domain.Usuario;
import com.uts.taller.repository.UsuarioRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Pone al usuario de la sesión en el modelo de todas las vistas (para el menú lateral). */
@ControllerAdvice
public class SesionAdvice {

    private final UsuarioRepository usuarios;

    public SesionAdvice(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @ModelAttribute("sesion")
    public Usuario sesion(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return usuarios.findByUsername(auth.getName()).orElse(null);
    }
}
