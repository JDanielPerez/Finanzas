package com.GestionDinero.finanzas.ingresos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos para crear o actualizar un ingreso. {@code afectaSaldo} es opcional (por defecto true):
 * si es true, el monto se suma al saldo de la cuenta destino.
 */
public record SolicitudIngreso(
        @NotNull LocalDate fecha,
        @NotNull @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal monto,
        @Size(max = 160) String descripcion,
        @NotNull Long categoriaId,
        @NotNull Long cuentaId,
        Boolean afectaSaldo) {
}
