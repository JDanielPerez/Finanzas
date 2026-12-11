package com.GestionDinero.finanzas.presupuestos;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Seguimiento de los presupuestos de un mes.
 *
 * <ul>
 *   <li>{@code avanceMes}: % del mes transcurrido (100 en meses pasados, 0 en futuros), para comparar
 *       el ritmo de gasto.</li>
 *   <li>{@code trm}: pesos por dólar usados para convertir; null si no hizo falta o no hay TRM.</li>
 *   <li>{@code totales}: por moneda de los presupuestos.</li>
 *   <li>{@code sinPresupuesto}: lo gastado en categorías sin presupuesto ese mes, por moneda del gasto.</li>
 * </ul>
 */
public record SeguimientoPresupuestos(
        YearMonth mes,
        BigDecimal avanceMes,
        BigDecimal trm,
        List<PresupuestoRespuesta> presupuestos,
        List<Total> totales,
        List<SinPresupuesto> sinPresupuesto) {

    public record Total(String moneda, BigDecimal presupuestado, BigDecimal gastado, BigDecimal restante,
                        BigDecimal porcentaje) {
    }

    public record SinPresupuesto(Long categoriaId, String categoriaNombre, String moneda, BigDecimal gastado,
                                 long cantidad) {
    }
}
