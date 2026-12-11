package com.GestionDinero.finanzas.gastosprogramados;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Registrar el pago del periodo actual de un gasto programado. Lo que no venga se toma del programado:
 * monto, moneda, cuenta y descripción (su nombre). {@code fecha} es cuándo se pagó (no puede ser futura);
 * {@code afectaSaldo} funciona igual que en un gasto (por defecto true).
 */
public record SolicitudPago(
        @NotNull LocalDate fecha,
        @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal monto,
        @Pattern(regexp = "[A-Z]{3}", message = "código de 3 letras, p. ej. COP o USD") String moneda,
        Long cuentaId,
        @Size(max = 160) String descripcion,
        Boolean afectaSaldo) {
}
