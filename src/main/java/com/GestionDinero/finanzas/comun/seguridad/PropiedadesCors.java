package com.GestionDinero.finanzas.comun.seguridad;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "finanzas.seguridad.cors")
public record PropiedadesCors(List<String> origenesPermitidos) {

    public PropiedadesCors {
        origenesPermitidos = origenesPermitidos == null ? List.of() : List.copyOf(origenesPermitidos);
    }
}
