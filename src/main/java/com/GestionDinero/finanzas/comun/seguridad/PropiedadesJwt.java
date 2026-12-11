package com.GestionDinero.finanzas.comun.seguridad;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "finanzas.seguridad.jwt")
public record PropiedadesJwt(String secreto, String emisor, Duration expiracion) {

    public static final int LONGITUD_MINIMA_SECRETO = 32;

    public PropiedadesJwt {
        if (secreto == null || secreto.length() < LONGITUD_MINIMA_SECRETO) {
            throw new IllegalStateException(
                    "Falta JWT_SECRET o tiene menos de " + LONGITUD_MINIMA_SECRETO + " caracteres");
        }
        if (emisor == null || emisor.isBlank()) {
            emisor = "finanzas";
        }
        if (expiracion == null) {
            expiracion = Duration.ofHours(8);
        }
    }
}
