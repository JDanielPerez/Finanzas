package com.GestionDinero.finanzas.presupuestos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Datos para crear o actualizar un presupuesto.
 *
 * <ul>
 *   <li>{@code mes} en formato AAAA-MM.</li>
 *   <li>{@code moneda} es opcional: por defecto COP.</li>
 * </ul>
 */
public record SolicitudPresupuesto(
        @NotNull Long categoriaId,
        @NotNull YearMonth mes,
        @NotNull @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal monto,
        @Pattern(regexp = "[A-Z]{3}", message = "código de 3 letras, p. ej. COP o USD") String moneda) {
}
