package com.GestionDinero.finanzas.categorias;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SolicitudCategoria(
        @NotBlank @Size(max = 80) String nombre,
        @NotNull TipoCategoria tipo,
        Boolean activa) {
}
