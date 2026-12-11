package com.GestionDinero.finanzas.auth;

import jakarta.validation.constraints.NotBlank;

public record SolicitudLogin(@NotBlank String email, @NotBlank String clave) {
}
