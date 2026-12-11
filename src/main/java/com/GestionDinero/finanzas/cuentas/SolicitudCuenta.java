package com.GestionDinero.finanzas.cuentas;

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
 * Datos para crear o actualizar una cuenta. Los campos opcionales dependen del tipo:
 * tarjeta de crédito usa cupo, diaCorte, diaPago y deudaUsd (deuda en dólares; saldo es la deuda en pesos); CDT usa fechaApertura y fechaVencimiento.
 * El tipo no se puede cambiar después de creada la cuenta.
 */
public record SolicitudCuenta(
        @NotNull TipoCuenta tipo,
        @NotBlank @Size(max = 80) String nombre,
        @Size(max = 80) String entidad,
        @Pattern(regexp = "\\d{4}", message = "deben ser 4 dígitos") String ultimosDigitos,
        @Pattern(regexp = "[A-Z]{3}", message = "debe ser un código ISO de 3 letras, p. ej. COP") String moneda,
        @NotNull @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal saldo,
        @DecimalMin(value = "0", message = "no puede ser negativa")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal deudaUsd,
        @DecimalMin(value = "0", message = "no puede ser negativa")
        @Digits(integer = 5, fraction = 2, message = "máximo 2 decimales") BigDecimal tasaEa,
        @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal cupo,
        @Min(1) @Max(31) Integer diaCorte,
        @Min(1) @Max(31) Integer diaPago,
        LocalDate fechaApertura,
        LocalDate fechaVencimiento,
        Boolean activa) {
}
