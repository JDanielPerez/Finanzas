package com.GestionDinero.finanzas.deudas;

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

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Deudas")
@RestController
@RequestMapping("/api/deudas")
@RequiredArgsConstructor
public class DeudaControlador {

    private final ServicioDeudas servicio;
    private final ServicioPlanDePago plan;

    @Operation(summary = "Listar mis deudas (primero las que hay que pagar, al final las saldadas)")
    @GetMapping
    public List<DeudaRespuesta> listar() {
        return servicio.listar();
    }

    @Operation(summary = "Plan de pago: avalancha, bola de nieve y solo mínimos con el mismo pago mensual (en pesos)")
    @GetMapping("/plan")
    public PlanDePago plan(@RequestParam(required = false) BigDecimal pagoMensual,
                           @RequestParam(defaultValue = "true") boolean incluirTarjetas) {
        return plan.plan(pagoMensual, incluirTarjetas);
    }

    @GetMapping("/{id}")
    public DeudaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DeudaRespuesta crear(@Valid @RequestBody SolicitudDeuda solicitud) {
        return servicio.crear(solicitud);
    }

    @PutMapping("/{id}")
    public DeudaRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudDeuda solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @Operation(summary = "Eliminar (los gastos de sus pagos se conservan como gastos normales)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }

    @Operation(summary = "Pagos registrados, del más reciente al más antiguo")
    @GetMapping("/{id}/abonos")
    public List<AbonoRespuesta> abonos(@PathVariable Long id) {
        return servicio.abonos(id);
    }

    @Operation(summary = "Registrar un pago (cuota o abono extra a capital)")
    @PostMapping("/{id}/abonos")
    @ResponseStatus(HttpStatus.CREATED)
    public RespuestaAbono registrarAbono(@PathVariable Long id, @Valid @RequestBody SolicitudAbono solicitud) {
        return servicio.registrarAbono(id, solicitud);
    }

    @Operation(summary = "Deshacer el último pago (devuelve el saldo y elimina su gasto)")
    @DeleteMapping("/{id}/abonos/{abonoId}")
    public DeudaRespuesta deshacerAbono(@PathVariable Long id, @PathVariable Long abonoId) {
        return servicio.deshacerAbono(id, abonoId);
    }
}
