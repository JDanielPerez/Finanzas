package com.GestionDinero.finanzas.deudas;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Plan de pago de todas las deudas con un pago mensual fijo, en pesos.
 *
 * @param pagoMensual      lo que se destina cada mes a deudas (incluye cuotas, seguros y extra)
 * @param pagoMinimo       suma de los pagos mínimos de hoy (cuotas; en tarjetas, estimado)
 * @param trm              TRM usada para pasar a pesos lo que está en dólares (null si no hubo)
 * @param recomendada      AVALANCHA o BOLA_DE_NIEVE
 * @param estrategias      avalancha, bola de nieve y solo mínimos, en ese orden
 * @param avisos           supuestos y deudas que quedaron por fuera
 */
public record PlanDePago(
        String moneda,
        BigDecimal pagoMensual,
        BigDecimal pagoMinimo,
        BigDecimal saldoTotal,
        BigDecimal trm,
        Estrategia recomendada,
        List<DeudaDelPlan> deudas,
        List<Resultado> estrategias,
        List<String> avisos) {

    /**
     * Una deuda tal como entra al plan.
     *
     * @param origen          DEUDA (módulo deudas) o TARJETA (cuenta tarjeta de crédito)
     * @param minimo          pago mínimo mensual (cuota con cargos; en tarjetas, estimado)
     * @param minimoEstimado  true en tarjetas: no se conoce su pago mínimo real
     */
    public record DeudaDelPlan(String origen, Long id, String nombre, BigDecimal saldo, BigDecimal tasaEa,
                               BigDecimal minimo, boolean minimoEstimado) {
    }

    /**
     * Resultado de una estrategia.
     *
     * @param meses      meses hasta quedar sin deudas (null si con ese pago alguna no se termina)
     * @param fechaLibre mes en que se paga la última (null si no se termina)
     * @param orden      en qué orden y en qué mes queda saldada cada deuda
     * @param cronograma mes a mes
     */
    public record Resultado(Estrategia estrategia, Integer meses, YearMonth fechaLibre, BigDecimal totalIntereses,
                            BigDecimal totalPagado, List<Saldada> orden, List<Mes> cronograma) {
    }

    /** Cuándo queda saldada una deuda (mes null = no se termina en 50 años). */
    public record Saldada(String origen, Long id, String nombre, Integer mes, YearMonth fecha, BigDecimal intereses) {
    }

    /**
     * Un mes del cronograma.
     *
     * @param enfoque  deuda que recibe el dinero extra ese mes (null si no hubo extra)
     * @param saldadas deudas que quedaron en cero ese mes
     */
    public record Mes(int numero, YearMonth mes, BigDecimal pago, BigDecimal intereses, BigDecimal saldo,
                      String enfoque, List<String> saldadas) {
    }
}
