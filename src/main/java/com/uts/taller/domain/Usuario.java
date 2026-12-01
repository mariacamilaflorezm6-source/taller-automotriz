package com.uts.taller.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    /** Hash BCrypt, nunca texto plano. */
    @Column(nullable = false)
    private String password;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(length = 120)
    private String correo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Rol rol;

    @Column(nullable = false)
    private boolean activo = true;

    protected Usuario() {
        // requerido por JPA
    }

    /** Crea un usuario activo. La contraseña debe llegar ya cifrada con BCrypt. */
    public static Usuario crear(String username, String passwordHash, String nombre, String correo, Rol rol) {
        if (username == null || username.isBlank()) {
            throw new ReglaNegocioException("El nombre de usuario es obligatorio.");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new ReglaNegocioException("La contraseña es obligatoria.");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("El nombre completo es obligatorio.");
        }
        if (rol == null) {
            throw new ReglaNegocioException("Todo usuario debe tener un rol.");
        }
        Usuario u = new Usuario();
        u.username = username.trim().toLowerCase();
        u.password = passwordHash;
        u.nombre = nombre.trim();
        u.correo = (correo == null || correo.isBlank()) ? null : correo.trim();
        u.rol = rol;
        u.activo = true;
        return u;
    }

    /** HU-04: una cuenta desactivada ya no puede autenticarse. */
    public void desactivar() {
        this.activo = false;
    }

    public void activar() {
        this.activo = true;
    }

    /** Desactiva la cuenta, impidiendo que un usuario se desactive a sí mismo. */
    public void desactivarPor(String usernameEjecutor) {
        if (usernameEjecutor != null && username.equalsIgnoreCase(usernameEjecutor)) {
            throw new ReglaNegocioException("No puede desactivar su propia cuenta.");
        }
        desactivar();
    }

    public boolean tieneRol(Rol... roles) {
        for (Rol r : roles) {
            if (this.rol == r) {
                return true;
            }
        }
        return false;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getNombre() { return nombre; }
    public String getCorreo() { return correo; }
    public Rol getRol() { return rol; }
    public String getPrimerNombre() { return nombre.split("\\s+")[0]; }
    public boolean isActivo() { return activo; }
}
