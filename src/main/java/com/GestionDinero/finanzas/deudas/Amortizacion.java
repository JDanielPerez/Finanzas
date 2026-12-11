package com.GestionDinero.finanzas.deudas;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Cálculos de amortización con cuota fija (sistema francés), que es como se pagan casi todos los
 * créditos de consumo en Colombia. La tasa mensual se obtiene de la efectiva anual:
 * {@code (1 + EA)^(1/12) − 1}.
 */
public final class Amortizacion {

    /** Tope de meses en las proyecciones (50 años). */
    public static final int MAX_MESES = 600;

    private Amortizacion() {
    }

    /** Tasa mensual (fracción, 0,0184 = 1,84 %) equivalente a una tasa E.A. en porcentaje. */
    public static double tasaMensual(BigDecimal tasaEaPorcentaje) {
        if (tasaEaPorcentaje == null || tasaEaPorcentaje.signum() <= 0) {
            return 0;
        }
        return Math.pow(1 + tasaEaPorcentaje.doubleValue() / 100.0, 1.0 / 12) - 1;
    }

    /** Intereses de un mes sobre el saldo, a 2 decimales. */
    public static BigDecimal interesMes(BigDecimal saldo, double tasaMensual) {
        return dinero(saldo.doubleValue() * tasaMensual);
    }

    /**
     * Cuántas cuotas faltan pagando {@code pago} (la parte de la cuota que va a capital e intereses).
     * null si el pago no alcanza a cubrir los intereses (la deuda nunca se termina).
     */
    public static Integer cuotasRestantes(double saldo, double tasaMensual, double pago) {
        if (saldo <= 0.005) {
            return 0;
        }
        if (pago <= 0 || pago <= saldo * tasaMensual + 0.005) {
            return null;
        }
        double n = tasaMensual == 0
                ? saldo / pago
                : -Math.log(1 - tasaMensual * saldo / pago) / Math.log(1 + tasaMensual);
        // Tolerancia para que 11,9999999 no sea 12 + 1
        return (int) Math.ceil(n - 1e-9);
    }

    /** Cuota (capital + intereses) que paga {@code saldo} en {@code meses} cuotas iguales. */
    public static double cuotaFija(double saldo, double tasaMensual, int meses) {
        if (meses <= 0) {
            return saldo;
        }
        if (tasaMensual == 0) {
            return saldo / meses;
        }
        return saldo * tasaMensual / (1 - Math.pow(1 + tasaMensual, -meses));
    }

    /** Intereses que faltan por pagar si se sigue pagando {@code pago} cada mes (null si nunca se termina). */
    public static BigDecimal interesesRestantes(double saldo, double tasaMensual, double pago) {
        if (cuotasRestantes(saldo, tasaMensual, pago) == null) {
            return null;
        }
        double total = 0;
        for (int mes = 0; mes < MAX_MESES && saldo > 0.005; mes++) {
            double interes = saldo * tasaMensual;
            total += interes;
            saldo = saldo + interes - Math.min(pago, saldo + interes);
        }
        return dinero(total);
    }

    public static BigDecimal dinero(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP);
    }
}
