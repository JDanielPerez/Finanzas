package com.GestionDinero.finanzas.gastos;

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

@Tag(name = "Gastos")
@RestController
@RequestMapping("/api/gastos")
@RequiredArgsConstructor
public class GastoControlador {

    private final ServicioGastos servicio;

    @Operation(summary = "Listar mis gastos, del más reciente al más antiguo (filtros opcionales)")
    @GetMapping
    public List<GastoRespuesta> listar(
            @Parameter(description = "Mes en formato AAAA-MM") @RequestParam(required = false) YearMonth mes,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long cuentaId) {
        return servicio.listar(new FiltroGastos(mes, categoriaId, cuentaId));
    }

    @Operation(summary = "Totales por moneda del gasto y por categoría, con los mismos filtros del listado")
    @GetMapping("/totales")
    public List<TotalesGastos> totales(
            @Parameter(description = "Mes en formato AAAA-MM") @RequestParam(required = false) YearMonth mes,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long cuentaId) {
        return servicio.totales(new FiltroGastos(mes, categoriaId, cuentaId));
    }

    @GetMapping("/{id}")
    public GastoRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @Operation(summary = "Registrar un gasto (si afectaSaldo, resta del saldo o suma a la deuda de la tarjeta)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GastoRespuesta crear(@Valid @RequestBody SolicitudGasto solicitud) {
        return servicio.crear(solicitud);
    }

    @Operation(summary = "Actualizar un gasto (ajusta las cuentas afectadas)")
    @PutMapping("/{id}")
    public GastoRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudGasto solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @Operation(summary = "Eliminar un gasto (si afectaba el saldo, revierte su efecto en la cuenta)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }
}
