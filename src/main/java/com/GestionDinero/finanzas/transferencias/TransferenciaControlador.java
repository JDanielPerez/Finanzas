package com.GestionDinero.finanzas.transferencias;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@Tag(name = "Transferencias")
@RestController
@RequestMapping("/api/transferencias")
@RequiredArgsConstructor
public class TransferenciaControlador {

    private final ServicioTransferencias servicio;

    @Operation(summary = "Listar mis transferencias, de la más reciente a la más antigua (filtros opcionales)")
    @GetMapping
    public List<TransferenciaRespuesta> listar(
            @Parameter(description = "Mes en formato AAAA-MM") @RequestParam(required = false) YearMonth mes,
            @Parameter(description = "Cuenta de origen o de destino") @RequestParam(required = false) Long cuentaId) {
        return servicio.listar(mes, cuentaId);
    }

    @GetMapping("/{id}")
    public TransferenciaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @Operation(summary = "Registrar una transferencia (resta del origen y suma al destino; a una deuda la registra como pago)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferenciaRespuesta crear(@Valid @RequestBody SolicitudTransferencia solicitud) {
        return servicio.crear(solicitud);
    }

    @Operation(summary = "Actualizar una transferencia (ajusta las cuentas y la deuda afectadas)")
    @PutMapping("/{id}")
    public TransferenciaRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudTransferencia solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @Operation(summary = "Eliminar una transferencia (revierte su efecto en las cuentas y en la deuda)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }
}
