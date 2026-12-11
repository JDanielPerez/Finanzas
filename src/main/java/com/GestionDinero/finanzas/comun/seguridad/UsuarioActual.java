package com.GestionDinero.finanzas.comun.seguridad;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Única fuente del id del usuario autenticado. Los servicios lo usan para
 * filtrar todos los datos; el cliente nunca envía su propio usuario_id.
 */
@Component
public class UsuarioActual {

    public Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return Long.valueOf(jwt.getSubject());
        }
        throw new AuthenticationCredentialsNotFoundException("No hay un usuario autenticado");
    }
}
