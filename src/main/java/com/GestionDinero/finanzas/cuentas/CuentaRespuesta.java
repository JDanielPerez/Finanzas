package com.GestionDinero.finanzas.cuentas;

import com.GestionDinero.finanzas.tasacambio.Trm;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/**
 * Cuenta con sus valores calculados. Los campos que no aplican al tipo no se envían.
 *
 * <ul>
 *   <li>Tarjeta de crédito: {@code disponible} = cupo − deuda en pesos − deuda en dólares × TRM
 *       (si no hay TRM, la deuda en dólares no se resta), próximas fechas de corte y pago.</li>
 *   <li>CDT: plazo, intereses estimados con interés compuesto sobre la tasa E.A.
 *       (antes de retención en la fuente), valor al vencimiento y días que faltan.</li>
 * </ul>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CuentaRespuesta(
        Long id,
        TipoCuenta tipo,
        String nombre,
        String entidad,
        String ultimosDigitos,
        String moneda,
        BigDecimal saldo,
        BigDecimal tasaEa,
        boolean activa,
        // Tarjeta de crédito (saldo = deuda en pesos)
        BigDecimal deudaUsd,
        BigDecimal deudaUsdEnPesos,
        BigDecimal trm,
        LocalDate fechaTrm,
        BigDecimal cupo,
        Integer diaCorte,
        Integer diaPago,
        BigDecimal disponible,
        LocalDate proximoCorte,
        LocalDate proximoPago,
        // CDT
        LocalDate fechaApertura,
        LocalDate fechaVencimiento,
        Long plazoDias,
        Long diasParaVencer,
        BigDecimal interesEstimado,
        BigDecimal valorAlVencimiento) {

    /** {@code trm} puede ser null si no hay TRM disponible; entonces la deuda en dólares no se convierte. */
    public static CuentaRespuesta de(Cuenta c, LocalDate hoy, Trm trm) {
        BigDecimal deudaUsdEnPesos = null;
        BigDecimal disponible = null;
        LocalDate proximoCorte = null;
        LocalDate proximoPago = null;
        if (c.getTipo() == TipoCuenta.TARJETA_CREDITO) {
            disponible = c.getCupo().subtract(c.getSaldo());
            if (c.getDeudaUsd() != null && trm != null) {
                deudaUsdEnPesos = c.getDeudaUsd().multiply(trm.valor()).setScale(2, RoundingMode.HALF_UP);
                disponible = disponible.subtract(deudaUsdEnPesos);
            }
            proximoCorte = proximaFecha(hoy, c.getDiaCorte());
            proximoPago = proximaFecha(hoy, c.getDiaPago());
        }

        Long plazoDias = null;
        Long diasParaVencer = null;
        BigDecimal interes = null;
        BigDecimal valorFinal = null;
        if (c.getTipo() == TipoCuenta.CDT) {
            plazoDias = ChronoUnit.DAYS.between(c.getFechaApertura(), c.getFechaVencimiento());
            diasParaVencer = Math.max(0, ChronoUnit.DAYS.between(hoy, c.getFechaVencimiento()));
            interes = interesCompuesto(c.getSaldo(), c.getTasaEa(), plazoDias);
            valorFinal = c.getSaldo().add(interes);
        }

        return new CuentaRespuesta(c.getId(), c.getTipo(), c.getNombre(), c.getEntidad(), c.getUltimosDigitos(),
                c.getMoneda(), c.getSaldo(), c.getTasaEa(), c.isActiva(),
                c.getDeudaUsd(), deudaUsdEnPesos,
                deudaUsdEnPesos == null ? null : trm.valor(), deudaUsdEnPesos == null ? null : trm.fecha(),
                c.getCupo(), c.getDiaCorte(), c.getDiaPago(), disponible, proximoCorte, proximoPago,
                c.getFechaApertura(), c.getFechaVencimiento(), plazoDias, diasParaVencer, interes, valorFinal);
    }

    /** Siguiente fecha (hoy incluido) con ese día del mes; si el mes es más corto, su último día. */
    static LocalDate proximaFecha(LocalDate hoy, int dia) {
        LocalDate esteMes = enMes(YearMonth.from(hoy), dia);
        return esteMes.isBefore(hoy) ? enMes(YearMonth.from(hoy).plusMonths(1), dia) : esteMes;
    }

    private static LocalDate enMes(YearMonth mes, int dia) {
        return mes.atDay(Math.min(dia, mes.lengthOfMonth()));
    }

    /** monto × ((1 + EA)^(días/365) − 1), redondeado a 2 decimales. */
    static BigDecimal interesCompuesto(BigDecimal monto, BigDecimal tasaEaPorcentaje, long dias) {
        double ea = tasaEaPorcentaje.doubleValue() / 100.0;
        double factor = Math.pow(1 + ea, dias / 365.0) - 1;
        return monto.multiply(new BigDecimal(factor, MathContext.DECIMAL64)).setScale(2, RoundingMode.HALF_UP);
    }
}
