package com.GestionDinero.finanzas.gastos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos para crear o actualizar un gasto.
 *
 * <ul>
 *   <li>{@code moneda} es opcional: por defecto la de la cuenta. Solo una tarjeta de crédito en
 *       pesos acepta además USD.</li>
 *   <li>{@code afectaSaldo} es opcional (por defecto true).</li>
 * </ul>
 */
public record SolicitudGasto(
        @NotNull LocalDate fecha,
        @NotNull @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal monto,
        @Pattern(regexp = "[A-Z]{3}", message = "código de 3 letras, p. ej. COP o USD") String moneda,
        @Size(max = 160) String descripcion,
        @NotNull Long categoriaId,
        @NotNull Long cuentaId,
        Boolean afectaSaldo) {
}
