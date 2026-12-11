package com.GestionDinero.finanzas.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticación")
@SecurityRequirements
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthControlador {

    private final ServicioAuth servicio;

    @Operation(summary = "Crear una cuenta y recibir un token")
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public RespuestaToken registrar(@Valid @RequestBody SolicitudRegistro solicitud) {
        return servicio.registrar(solicitud);
    }

    @Operation(summary = "Iniciar sesión y recibir un token")
    @PostMapping("/login")
    public RespuestaToken login(@Valid @RequestBody SolicitudLogin solicitud) {
        return servicio.iniciarSesion(solicitud);
    }
}
