package com.GestionDinero.finanzas.gastosprogramados;

import com.GestionDinero.finanzas.gastos.GastoRespuesta;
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

@Tag(name = "Gastos programados")
@RestController
@RequestMapping("/api/gastos-programados")
@RequiredArgsConstructor
public class GastoProgramadoControlador {

    private final ServicioGastosProgramados servicio;

    @Operation(summary = "Listar mis gastos programados (primero los activos, por próxima fecha)")
    @GetMapping
    public List<GastoProgramadoRespuesta> listar() {
        return servicio.listar();
    }

    @Operation(summary = "Pagos pendientes de aquí a N días (por defecto 30), incluidos los vencidos")
    @GetMapping("/proximos")
    public List<GastoProgramadoRespuesta> proximos(@RequestParam(defaultValue = "30") int dias) {
        return servicio.proximos(dias);
    }

    @GetMapping("/{id}")
    public GastoProgramadoRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @Operation(summary = "Gastos registrados como pagos de este gasto programado")
    @GetMapping("/{id}/pagos")
    public List<GastoRespuesta> pagos(@PathVariable Long id) {
        return servicio.pagos(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GastoProgramadoRespuesta crear(@Valid @RequestBody SolicitudGastoProgramado solicitud) {
        return servicio.crear(solicitud);
    }

    @PutMapping("/{id}")
    public GastoProgramadoRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudGastoProgramado solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @Operation(summary = "Eliminar (los pagos ya registrados se conservan como gastos)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }

    @Operation(summary = "Registrar el pago del periodo: crea el gasto y avanza la próxima fecha")
    @PostMapping("/{id}/pagos")
    @ResponseStatus(HttpStatus.CREATED)
    public RespuestaPago registrarPago(@PathVariable Long id, @Valid @RequestBody SolicitudPago solicitud) {
        return servicio.registrarPago(id, solicitud);
    }

    @Operation(summary = "Omitir el periodo actual: avanza la próxima fecha sin crear gasto")
    @PostMapping("/{id}/omitir")
    public GastoProgramadoRespuesta omitir(@PathVariable Long id) {
        return servicio.omitir(id);
    }
}
