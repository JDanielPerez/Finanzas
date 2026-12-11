package com.GestionDinero.finanzas.deudas;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Registrar un pago a una deuda.
 *
 * <ul>
 *   <li>{@code capital}, {@code intereses}, {@code cargos}: opcionales, los tres o ninguno, y deben sumar
 *       {@code monto} (se copian del extracto). Si no vienen: en una CUOTA primero cargos, luego intereses
 *       del mes y el resto a capital; en un ABONO_CAPITAL todo es capital.</li>
 *   <li>{@code cuentaId}: cuenta de donde salió la plata. Si viene, se crea el gasto (categoría
 *       {@code categoriaId} o la de la deuda) con las reglas de Gastos ({@code afectaSaldo} igual).
 *       null = el pago no se registra en ninguna cuenta (p. ej. lo pagó otra persona).</li>
 *   <li>{@code reducir}: solo en ABONO_CAPITAL con cuota; PLAZO (por defecto) o CUOTA.</li>
 * </ul>
 */
public record SolicitudAbono(
        @NotNull LocalDate fecha,
        @NotNull TipoAbono tipo,
        @NotNull @DecimalMin(value = "0", inclusive = false, message = "debe ser mayor que 0")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal monto,
        @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal capital,
        @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal intereses,
        @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 17, fraction = 2, message = "máximo 2 decimales") BigDecimal cargos,
        Long cuentaId,
        Long categoriaId,
        Boolean afectaSaldo,
        @Size(max = 160) String descripcion,
        ReducirCon reducir) {
}
