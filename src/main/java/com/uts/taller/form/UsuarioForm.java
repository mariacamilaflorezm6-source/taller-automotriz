package com.uts.taller.form;

import com.uts.taller.domain.Rol;
import jakarta.validation.constraints.*;

public class UsuarioForm {

    @NotBlank(message = "El usuario es obligatorio")
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,40}$", message = "3 a 40 caracteres: letras, números, punto, guion")
    private String username;

    @NotBlank(message = "El nombre completo es obligatorio")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String nombre;

    @Email(message = "Correo no válido")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String correo;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, max = 72, message = "Debe tener entre 8 y 72 caracteres")
    private String password;

    @NotNull(message = "Seleccione un rol")
    private Rol rol;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public Rol getRol() { return rol; }
    public void setRol(Rol rol) { this.rol = rol; }
}
