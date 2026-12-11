package com.GestionDinero.finanzas.presupuestos;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Presupuesto con su seguimiento: lo gastado en el mes (en la moneda del presupuesto), lo que queda
 * (negativo si se pasó), el porcentaje usado y el estado.
 *
 * <ul>
 *   <li>{@code incluyeConversion}: parte de lo gastado se convirtió desde la otra moneda con la TRM.</li>
 *   <li>{@code gastosSinConvertir}: gastos en otra moneda que no se pudieron convertir (no hay TRM) y no
 *       están sumados en {@code gastado}.</li>
 * </ul>
 */
public record PresupuestoRespuesta(
        Long id,
        Long categoriaId,
        String categoriaNombre,
        boolean categoriaActiva,
        YearMonth mes,
        BigDecimal monto,
        String moneda,
        BigDecimal gastado,
        BigDecimal restante,
        BigDecimal porcentaje,
        EstadoPresupuesto estado,
        long cantidadGastos,
        boolean incluyeConversion,
        long gastosSinConvertir) {
}
