package com.GestionDinero.finanzas.ingresos;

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

@Tag(name = "Ingresos")
@RestController
@RequestMapping("/api/ingresos")
@RequiredArgsConstructor
public class IngresoControlador {

    private final ServicioIngresos servicio;

    @Operation(summary = "Listar mis ingresos, del más reciente al más antiguo (filtros opcionales)")
    @GetMapping
    public List<IngresoRespuesta> listar(
            @Parameter(description = "Mes en formato AAAA-MM") @RequestParam(required = false) YearMonth mes,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long cuentaId) {
        return servicio.listar(new FiltroIngresos(mes, categoriaId, cuentaId));
    }

    @Operation(summary = "Totales por moneda y por categoría, con los mismos filtros del listado")
    @GetMapping("/totales")
    public List<TotalesIngresos> totales(
            @Parameter(description = "Mes en formato AAAA-MM") @RequestParam(required = false) YearMonth mes,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long cuentaId) {
        return servicio.totales(new FiltroIngresos(mes, categoriaId, cuentaId));
    }

    @GetMapping("/{id}")
    public IngresoRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @Operation(summary = "Registrar un ingreso (si afectaSaldo, suma el monto a la cuenta)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IngresoRespuesta crear(@Valid @RequestBody SolicitudIngreso solicitud) {
        return servicio.crear(solicitud);
    }

    @Operation(summary = "Actualizar un ingreso (ajusta el saldo de las cuentas afectadas)")
    @PutMapping("/{id}")
    public IngresoRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudIngreso solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @Operation(summary = "Eliminar un ingreso (si afectaba el saldo, lo resta de la cuenta)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }
}
