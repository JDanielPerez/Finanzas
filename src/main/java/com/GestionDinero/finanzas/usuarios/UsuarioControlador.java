package com.GestionDinero.finanzas.usuarios;

import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
import com.GestionDinero.finanzas.comun.web.RecursoNoEncontradoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Usuarios")
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
public class UsuarioControlador {

    private final UsuarioRepositorio repositorio;
    private final UsuarioActual usuarioActual;

    @Operation(summary = "Datos del usuario autenticado")
    @GetMapping("/yo")
    public UsuarioRespuesta yo() {
        return repositorio.findById(usuarioActual.id())
                .map(UsuarioRespuesta::de)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }
}
