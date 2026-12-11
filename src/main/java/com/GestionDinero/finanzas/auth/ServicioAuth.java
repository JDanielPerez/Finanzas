package com.GestionDinero.finanzas.auth;

import com.GestionDinero.finanzas.comun.seguridad.ServicioTokens;
import com.GestionDinero.finanzas.comun.web.ConflictoException;
import com.GestionDinero.finanzas.comun.web.CredencialesInvalidasException;
import com.GestionDinero.finanzas.usuarios.Usuario;
import com.GestionDinero.finanzas.usuarios.UsuarioRepositorio;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ServicioAuth {

    private final UsuarioRepositorio usuarios;
    private final PasswordEncoder codificador;
    private final ServicioTokens tokens;

    @Transactional
    public RespuestaToken registrar(SolicitudRegistro solicitud) {
        String email = normalizar(solicitud.email());
        if (usuarios.existsByEmailIgnoreCase(email)) {
            throw new ConflictoException("Ya existe una cuenta con ese correo");
        }
        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setNombre(solicitud.nombre().trim());
        usuario.setClaveHash(codificador.encode(solicitud.clave()));
        usuarios.save(usuario);
        return emitir(usuario);
    }

    @Transactional(readOnly = true)
    public RespuestaToken iniciarSesion(SolicitudLogin solicitud) {
        Usuario usuario = usuarios.findByEmailIgnoreCase(normalizar(solicitud.email()))
                .filter(Usuario::isActivo)
                .filter(u -> codificador.matches(solicitud.clave(), u.getClaveHash()))
                .orElseThrow(CredencialesInvalidasException::new);
        return emitir(usuario);
    }

    private RespuestaToken emitir(Usuario usuario) {
        ServicioTokens.TokenEmitido token = tokens.emitir(usuario);
        return RespuestaToken.bearer(token.valor(), token.expiraEn());
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
