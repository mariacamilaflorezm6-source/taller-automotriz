package com.uts.taller.config;

import com.uts.taller.domain.BahiaTaller;
import com.uts.taller.domain.Rol;
import com.uts.taller.domain.Usuario;
import com.uts.taller.domain.Vehiculo;
import com.uts.taller.repository.BahiaTallerRepository;
import com.uts.taller.repository.UsuarioRepository;
import com.uts.taller.repository.VehiculoRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Datos de demostración. Solo perfiles dev y neon (clase): en prod no hay credenciales predefinidas. */
@Component
@Profile({"dev", "neon"})
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarios;
    private final VehiculoRepository vehiculos;
    private final BahiaTallerRepository bahias;
    private final PasswordEncoder encoder;

    public DataSeeder(UsuarioRepository usuarios, VehiculoRepository vehiculos,
                      BahiaTallerRepository bahias, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.vehiculos = vehiculos;
        this.bahias = bahias;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (usuarios.count() == 0) {
            crearUsuario("admin", "admin123", "Ana Administradora", Rol.ADMIN);
            crearUsuario("asesor", "asesor123", "Andrés Asesor", Rol.ASESOR_SERVICIO);
            crearUsuario("mecanico", "mecanico123", "Mario Mecánico", Rol.MECANICO);
            crearUsuario("patio", "patio123", "Paula Patio", Rol.ENCARGADO_PATIO);
            crearUsuario("jefe", "jefe1234", "Jorge Jefe de Taller", Rol.JEFE_TALLER);
        }
        if (bahias.count() == 0) {
            for (int i = 1; i <= 5; i++) {
                bahias.save(new BahiaTaller("B0" + i, "Bahía " + i));
            }
            BahiaTaller mantenimiento = new BahiaTaller("B06", "Bahía 6");
            mantenimiento.ponerEnMantenimiento();
            bahias.save(mantenimiento);
        }
        if (vehiculos.count() == 0) {
            vehiculos.save(Vehiculo.registrar("ABC123", "Chevrolet", "Spark GT", 2018,
                    "Rojo", "Carlos Pérez", "3001234567"));
        }
    }

    private void crearUsuario(String username, String clave, String nombre, Rol rol) {
        usuarios.save(Usuario.crear(username, encoder.encode(clave), nombre,
                username + "@taller.local", rol));
    }
}
