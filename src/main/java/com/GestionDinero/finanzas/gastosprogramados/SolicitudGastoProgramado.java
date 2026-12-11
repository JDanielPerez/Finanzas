package com.GestionDinero.finanzas.gastosprogramados;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos para crear o actualizar un gasto programado.
 *
 * <ul>
 *   <li>{@code proximaFecha}: fecha del próximo pago; su día del mes queda como día de pago de
 *       referencia. Obligatoria al crear; al editar, null deja el gasto sin pagos pendientes.</li>
 *   <li>{@code moneda} opcional (por defecto la de la cuenta); una tarjeta en pesos acepta USD.</li>
 *   <li>{@code montoEstimado} y {@code activo} opcionales (false y true por defecto).</li>
 * </ul>
 */
public record SolicitudGastoProgramado(
        @NotBlank @Size(max = 80) String nombre,
        @NotNull @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal monto,
        @Pattern(regexp = "[A-Z]{3}", message = "código de 3 letras, p. ej. COP o USD") String moneda,
        Boolean montoEstimado,
        @NotNull Long categoriaId,
        @NotNull Long cuentaId,
        @NotNull Frecuencia frecuencia,
        LocalDate proximaFecha,
        LocalDate fechaFin,
        Boolean activo) {
}
