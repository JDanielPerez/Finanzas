package com.GestionDinero.finanzas.deudas;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Deuda con sus valores calculados (estimados con cuota fija y la tasa E.A.; el extracto del banco
 * manda si hay diferencias):
 *
 * <ul>
 *   <li>{@code tasaMensual}: tasa mes vencido equivalente, en %.</li>
 *   <li>{@code interesMes} y {@code capitalMes}: cómo se repartiría hoy la próxima cuota.</li>
 *   <li>{@code cuotasRestantes}, {@code fechaFinEstimada}, {@code interesesRestantes}: si se sigue
 *       pagando la cuota actual. null si no hay cuota o si la cuota no cubre los intereses
 *       ({@code cuotaInsuficiente}).</li>
 *   <li>{@code progreso}: % del monto inicial ya pagado (capital).</li>
 * </ul>
 */
public record DeudaRespuesta(
        Long id,
        TipoDeuda tipo,
        String nombre,
        String acreedor,
        String moneda,
        BigDecimal montoInicial,
        BigDecimal saldo,
        BigDecimal tasaEa,
        BigDecimal tasaMensual,
        BigDecimal cuota,
        BigDecimal cargosMensuales,
        Integer diaPago,
        LocalDate proximaCuota,
        LocalDate fechaInicio,
        Integer plazoMeses,
        Long cuentaId,
        String cuentaNombre,
        Long categoriaId,
        String categoriaNombre,
        String notas,
        EstadoDeuda estado,
        Long diasParaPago,
        BigDecimal interesMes,
        BigDecimal capitalMes,
        Integer cuotasRestantes,
        LocalDate fechaFinEstimada,
        BigDecimal interesesRestantes,
        boolean cuotaInsuficiente,
        BigDecimal totalPagado,
        BigDecimal progreso) {

    static final int DIAS_PROXIMA = 7;

    static DeudaRespuesta de(Deuda d, LocalDate hoy, BigDecimal totalPagado) {
        double tm = Amortizacion.tasaMensual(d.getTasaEa());
        double saldo = d.getSaldo().doubleValue();
        boolean saldada = d.saldada();

        BigDecimal interesMes = saldada ? BigDecimal.ZERO.setScale(2) : Amortizacion.interesMes(d.getSaldo(), tm);
        BigDecimal capitalMes = null;
        Integer restantes = null;
        LocalDate fin = null;
        BigDecimal interesesRestantes = null;
        boolean insuficiente = false;
        if (!saldada && d.getCuota() != null) {
            double pago = d.getCuota().subtract(d.cargos()).doubleValue();
            restantes = Amortizacion.cuotasRestantes(saldo, tm, pago);
            insuficiente = restantes == null;
            if (!insuficiente) {
                capitalMes = Amortizacion.dinero(Math.min(saldo, pago - interesMes.doubleValue()));
                interesesRestantes = Amortizacion.interesesRestantes(saldo, tm, pago);
                LocalDate base = d.getProximaCuota() != null ? d.getProximaCuota() : hoy.plusMonths(1);
                fin = base.plusMonths(restantes - 1L);
            }
        }

        Long dias = saldada || d.getProximaCuota() == null ? null : ChronoUnit.DAYS.between(hoy, d.getProximaCuota());
        EstadoDeuda estado;
        if (saldada) {
            estado = EstadoDeuda.SALDADA;
        } else if (dias == null) {
            estado = EstadoDeuda.SIN_FECHA;
        } else if (dias < 0) {
            estado = EstadoDeuda.VENCIDA;
        } else if (dias <= DIAS_PROXIMA) {
            estado = EstadoDeuda.PROXIMA;
        } else {
            estado = EstadoDeuda.AL_DIA;
        }

        BigDecimal progreso = null;
        if (d.getMontoInicial() != null && d.getMontoInicial().signum() > 0) {
            BigDecimal pagado = d.getMontoInicial().subtract(d.getSaldo()).max(BigDecimal.ZERO);
            progreso = pagado.multiply(BigDecimal.valueOf(100))
                    .divide(d.getMontoInicial(), 2, RoundingMode.HALF_UP)
                    .min(BigDecimal.valueOf(100).setScale(2));
        }

        return new DeudaRespuesta(d.getId(), d.getTipo(), d.getNombre(), d.getAcreedor(), d.getMoneda(),
                d.getMontoInicial(), d.getSaldo(), d.getTasaEa(),
                BigDecimal.valueOf(tm * 100).setScale(2, RoundingMode.HALF_UP),
                d.getCuota(), d.getCargosMensuales(), d.getDiaPago(), d.getProximaCuota(),
                d.getFechaInicio(), d.getPlazoMeses(),
                d.getCuenta() == null ? null : d.getCuenta().getId(),
                d.getCuenta() == null ? null : d.getCuenta().getNombre(),
                d.getCategoria() == null ? null : d.getCategoria().getId(),
                d.getCategoria() == null ? null : d.getCategoria().getNombre(),
                d.getNotas(), estado, dias, interesMes, capitalMes, restantes, fin, interesesRestantes,
                insuficiente, totalPagado == null ? BigDecimal.ZERO.setScale(2) : totalPagado.setScale(2, RoundingMode.HALF_UP),
                progreso);
    }
}
