package com.GestionDinero.finanzas.cuentas;

import io.swagger.v3.oas.annotations.Operation;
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

import java.util.List;

@Tag(name = "Cuentas")
@RestController
@RequestMapping("/api/cuentas")
@RequiredArgsConstructor
public class CuentaControlador {

    private final ServicioCuentas servicio;

    @Operation(summary = "Listar mis cuentas (opcionalmente por tipo)")
    @GetMapping
    public List<CuentaRespuesta> listar(@RequestParam(required = false) TipoCuenta tipo) {
        return servicio.listar(tipo);
    }

    @Operation(summary = "Totales por moneda: activos, deuda de tarjetas y neto")
    @GetMapping("/resumen")
    public List<ResumenCuentas> resumen() {
        return servicio.resumen();
    }

    @GetMapping("/{id}")
    public CuentaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CuentaRespuesta crear(@Valid @RequestBody SolicitudCuenta solicitud) {
        return servicio.crear(solicitud);
    }

    @PutMapping("/{id}")
    public CuentaRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudCuenta solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }
}
