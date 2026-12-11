package com.GestionDinero.finanzas.presupuestos;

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

@Tag(name = "Presupuestos")
@RestController
@RequestMapping("/api/presupuestos")
@RequiredArgsConstructor
public class PresupuestoControlador {

    private final ServicioPresupuestos servicio;

    @Operation(summary = "Presupuestos de un mes con lo gastado, lo que queda y los gastos sin presupuesto")
    @GetMapping
    public SeguimientoPresupuestos seguimiento(
            @Parameter(description = "Mes en formato AAAA-MM (por defecto el actual)") @RequestParam(required = false) YearMonth mes) {
        return servicio.seguimiento(mes);
    }

    @GetMapping("/{id}")
    public PresupuestoRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @Operation(summary = "Crear el presupuesto de una categoría de gastos para un mes")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PresupuestoRespuesta crear(@Valid @RequestBody SolicitudPresupuesto solicitud) {
        return servicio.crear(solicitud);
    }

    @PutMapping("/{id}")
    public PresupuestoRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudPresupuesto solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }

    @Operation(summary = "Copiar los presupuestos de un mes a otro (omite las categorías que ya tienen presupuesto o están inactivas)")
    @PostMapping("/copiar")
    public ResultadoCopia copiar(@Valid @RequestBody SolicitudCopia solicitud) {
        return servicio.copiar(solicitud);
    }
}
