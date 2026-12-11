package com.GestionDinero.finanzas.deudas;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos para crear o actualizar una deuda.
 *
 * <ul>
 *   <li>{@code saldo}: capital que se debe hoy (en el extracto suele llamarse "saldo de capital").</li>
 *   <li>{@code cuota}: pago mensual total, incluidos {@code cargosMensuales} (seguros). Opcional.</li>
 *   <li>{@code proximaCuota}: fecha del próximo pago; su día queda como día de pago. Requiere cuota.</li>
 *   <li>{@code cuentaId} y {@code categoriaId}: valores por defecto al registrar pagos. Opcionales.</li>
 * </ul>
 */
public record SolicitudDeuda(
        @NotNull TipoDeuda tipo,
        @NotBlank @Size(max = 80) String nombre,
        @Size(max = 80) String acreedor,
        @Pattern(regexp = "[A-Z]{3}", message = "código de 3 letras, p. ej. COP o USD") String moneda,
        @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal montoInicial,
        @NotNull @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal saldo,
        @NotNull @DecimalMin(value = "0", message = "no puede ser negativa") @DecimalMax(value = "200", message = "máximo 200 %")
        @Digits(integer = 3, fraction = 2, message = "máximo 2 decimales") BigDecimal tasaEa,
        @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal cuota,
        @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal cargosMensuales,
        LocalDate proximaCuota,
        LocalDate fechaInicio,
        @Min(value = 1, message = "mínimo 1 mes") @Max(value = 600, message = "máximo 600 meses") Integer plazoMeses,
        Long cuentaId,
        Long categoriaId,
        @Size(max = 255) String notas) {
}
