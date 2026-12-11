package com.GestionDinero.finanzas.auth;

import java.time.Instant;

public record RespuestaToken(String token, String tipo, Instant expiraEn) {

    public static RespuestaToken bearer(String token, Instant expiraEn) {
        return new RespuestaToken(token, "Bearer", expiraEn);
    }
}
