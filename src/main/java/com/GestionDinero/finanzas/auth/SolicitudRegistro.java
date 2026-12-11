package com.GestionDinero.finanzas.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitudRegistro(
        @NotBlank @Email @Size(max = 160) String email,
        @NotBlank @Size(max = 120) String nombre,
        @NotBlank @Size(min = 10, max = 72, message = "La contraseña debe tener entre 10 y 72 caracteres") String clave) {
}
