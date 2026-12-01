package com.uts.taller.config;

import com.uts.taller.domain.Rol;
import com.uts.taller.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/** Matriz de autorización por rol (sección 11 del documento de diseño). */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = Rol.ADMIN.name();
    private static final String ASESOR = Rol.ASESOR_SERVICIO.name();
    private static final String MECANICO = Rol.MECANICO.name();
    private static final String PATIO = Rol.ENCARGADO_PATIO.name();
    private static final String JEFE = Rol.JEFE_TALLER.name();

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Las cuentas con activo = false no pueden autenticarse (disabled). */
    @Bean
    public UserDetailsService userDetailsService(UsuarioRepository usuarios) {
        return username -> usuarios.findByUsername(username.trim().toLowerCase())
                .map(u -> User.withUsername(u.getUsername())
                        .password(u.getPassword())
                        .roles(u.getRol().name())
                        .disabled(!u.isActivo())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           @Value("${spring.h2.console.enabled:false}") boolean h2Console)
            throws Exception {

        http.authorizeHttpRequests(auth -> {
            auth.requestMatchers(m("/"), m("/login"), m("/css/**"), m("/js/**"), m("/error")).permitAll();

            if (h2Console) { // solo perfil dev
                auth.requestMatchers(PathRequest.toH2Console()).hasRole(ADMIN);
            }

            auth.requestMatchers(m("/usuarios/**")).hasRole(ADMIN);

            auth.requestMatchers(m("/vehiculos/nuevo"), m(HttpMethod.POST, "/vehiculos/**")).hasAnyRole(ASESOR, ADMIN);
            auth.requestMatchers(m(HttpMethod.GET, "/vehiculos/**")).hasAnyRole(ASESOR, ADMIN, JEFE);
            auth.requestMatchers(m("/vehiculos/**")).denyAll();

            // Órdenes: ingreso solo ASESOR; diagnóstico y reparación solo MECANICO; consulta para los cuatro roles
            auth.requestMatchers(m("/ordenes/nueva"), m(HttpMethod.POST, "/ordenes/nueva")).hasRole(ASESOR);
            auth.requestMatchers(m(HttpMethod.POST, "/ordenes/*/diagnostico/**"),
                    m(HttpMethod.POST, "/ordenes/*/reparacion/**")).hasRole(MECANICO);
            auth.requestMatchers(m(HttpMethod.POST, "/ordenes/*/aprobar"),
                    m("/ordenes/*/cierre")).hasRole(JEFE);
            auth.requestMatchers(m(HttpMethod.GET, "/ordenes/**")).hasAnyRole(ASESOR, MECANICO, PATIO, JEFE);
            auth.requestMatchers(m("/ordenes/**")).denyAll();

            // Evidencias: cada rol sube lo suyo (el dominio valida el tipo); la foto también la puede ver el JEFE
            auth.requestMatchers(m(HttpMethod.GET, "/evidencias/archivo/**")).hasAnyRole(ASESOR, MECANICO, PATIO, JEFE);
            auth.requestMatchers(m("/evidencias/**")).hasAnyRole(ASESOR, MECANICO, PATIO);

            // Auditoría: historial y anulación de líneas (jefe de taller y administrador)
            auth.requestMatchers(m("/auditoria/**")).hasAnyRole(JEFE, ADMIN);

            auth.requestMatchers(m(HttpMethod.GET, "/patio/**")).hasAnyRole(PATIO, JEFE);
            auth.requestMatchers(m("/patio/**")).hasRole(PATIO);

            auth.anyRequest().authenticated(); // "/inicio" (panel): todos los autenticados
        });

        http.formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/inicio", true)
                .permitAll());

        http.logout(logout -> logout
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .permitAll());

        if (h2Console) {
            http.csrf(csrf -> csrf.ignoringRequestMatchers(PathRequest.toH2Console()));
            http.headers(h -> h.frameOptions(f -> f.sameOrigin()));
        }

        return http.build();
    }

    private static RequestMatcher m(String patron) {
        return PathPatternRequestMatcher.withDefaults().matcher(patron);
    }

    private static RequestMatcher m(HttpMethod metodo, String patron) {
        return PathPatternRequestMatcher.withDefaults().matcher(metodo, patron);
    }
}
