package com.GestionDinero.finanzas.transferencias;

import com.GestionDinero.finanzas.deudas.TipoAbono;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos para crear o actualizar una transferencia.
 *
 * <ul>
 *   <li>{@code monto}: lo que sale de la cuenta origen, en su moneda.</li>
 *   <li>Destino: {@code cuentaDestinoId} o {@code deudaId}, uno de los dos.</li>
 *   <li>{@code monedaDestino}: opcional, por defecto la de la cuenta destino (o la de la deuda). Una tarjeta
 *       de crédito en pesos acepta también USD: el pago baja la deuda en dólares.</li>
 *   <li>{@code montoDestino}: obligatorio solo si la moneda destino es distinta a la de la cuenta origen
 *       (p. ej. 100 USD de la tarjeta pagados con 400.000 COP de ahorros: monto 400000, montoDestino 100;
 *       la TRM se calcula). Si son iguales, se omite o debe ser igual al monto.</li>
 *   <li>{@code tipoAbono}: solo con deuda; CUOTA (por defecto) o ABONO_CAPITAL.</li>
 * </ul>
 */
public record SolicitudTransferencia(
        @NotNull LocalDate fecha,
        @NotNull Long cuentaOrigenId,
        @NotNull @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal monto,
        Long cuentaDestinoId,
        Long deudaId,
        @Pattern(regexp = "[A-Z]{3}", message = "código de 3 letras, p. ej. COP o USD") String monedaDestino,
        @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal montoDestino,
        TipoAbono tipoAbono,
        @Size(max = 160) String descripcion) {
}
