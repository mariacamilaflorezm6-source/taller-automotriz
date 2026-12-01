package com.uts.taller.config;

import com.uts.taller.domain.ReglaNegocioException;
import com.uts.taller.domain.Rol;
import com.uts.taller.domain.Usuario;
import com.uts.taller.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Perfil prod: no hay usuarios de demostración. Si la base está vacía se crea UN administrador con
 * las credenciales de las variables de entorno ADMIN_USERNAME y ADMIN_PASSWORD (obligatorias).
 */
@Component
@Profile("prod")
public class AdminInicial implements CommandLineRunner {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public AdminInicial(UsuarioRepository usuarios, PasswordEncoder encoder,
                        @Value("${taller.admin.username:}") String username,
                        @Value("${taller.admin.password:}") String password) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (usuarios.count() > 0) {
            return;
        }
        if (username.isBlank() || password.length() < 10) {
            throw new IllegalStateException("Base vacía: defina ADMIN_USERNAME y ADMIN_PASSWORD "
                    + "(mínimo 10 caracteres) para crear el administrador inicial.");
        }
        try {
            usuarios.save(Usuario.crear(username, encoder.encode(password), "Administrador", null, Rol.ADMIN));
        } catch (ReglaNegocioException e) {
            throw new IllegalStateException("No se pudo crear el administrador inicial: " + e.getMessage(), e);
        }
    }
}
