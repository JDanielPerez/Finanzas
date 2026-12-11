package com.GestionDinero.finanzas.gastosprogramados;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/** Cada cuánto se repite un gasto programado. */
public enum Frecuencia {
    SEMANAL(0, 1),
    MENSUAL(1, 0),
    BIMESTRAL(2, 0),
    TRIMESTRAL(3, 0),
    SEMESTRAL(6, 0),
    ANUAL(12, 0);

    private final int meses;
    private final int semanas;

    Frecuencia(int meses, int semanas) {
        this.meses = meses;
        this.semanas = semanas;
    }

    /**
     * Fecha de pago siguiente a {@code fecha}. En frecuencias por meses se respeta el día de
     * referencia: con día 31, después del 28 de febrero viene el 31 de marzo.
     */
    public LocalDate siguiente(LocalDate fecha, int diaPago) {
        if (semanas > 0) {
            return fecha.plusWeeks(semanas);
        }
        LocalDate mes = fecha.plusMonths(meses);
        return mes.withDayOfMonth(Math.min(diaPago, mes.lengthOfMonth()));
    }

    /** Equivalente mensual de un monto con esta frecuencia (semanal: × 52 / 12). */
    public BigDecimal mensual(BigDecimal monto) {
        BigDecimal r = semanas > 0
                ? monto.multiply(BigDecimal.valueOf(52)).divide(BigDecimal.valueOf(12L * semanas), 2, RoundingMode.HALF_UP)
                : monto.divide(BigDecimal.valueOf(meses), 2, RoundingMode.HALF_UP);
        return r.setScale(2, RoundingMode.HALF_UP);
    }
}
