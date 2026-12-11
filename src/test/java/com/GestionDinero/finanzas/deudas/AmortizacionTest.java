package com.GestionDinero.finanzas.deudas;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AmortizacionTest {

    @Test
    void tasaMensualEquivalente() {
        // 12,68 % E.A. ≈ 1 % mensual
        assertThat(Amortizacion.tasaMensual(new BigDecimal("12.68"))).isBetween(0.00999, 0.01001);
        assertThat(Amortizacion.tasaMensual(BigDecimal.ZERO)).isZero();
    }

    @Test
    void cuotaFijaYCuotasRestantesSonInversas() {
        double tm = Amortizacion.tasaMensual(new BigDecimal("24"));
        double cuota = Amortizacion.cuotaFija(10_000_000, tm, 36);
        assertThat(Amortizacion.cuotasRestantes(10_000_000, tm, cuota)).isEqualTo(36);
        assertThat(Amortizacion.cuotasRestantes(10_000_000, tm, 100_000)).isNull(); // no cubre intereses
        assertThat(Amortizacion.cuotasRestantes(1_200, 0, 100)).isEqualTo(12);
        assertThat(Amortizacion.interesesRestantes(1_200, 0, 100)).isEqualByComparingTo("0");
    }

    private static PlanDePago.Resultado resultado(Estrategia e, int meses, String intereses, int primera) {
        return new PlanDePago.Resultado(e, meses, YearMonth.of(2027, 1), new BigDecimal(intereses), BigDecimal.ZERO,
                List.of(new PlanDePago.Saldada("DEUDA", 1L, "X", primera, YearMonth.of(2027, 1), BigDecimal.ZERO)), List.of());
    }

    @Test
    void recomiendaBolaDeNieveSoloSiCuestaCasiLoMismoYGanaAntes() {
        var avalancha = resultado(Estrategia.AVALANCHA, 20, "1000000", 8);
        assertThat(ServicioPlanDePago.recomendar(avalancha, resultado(Estrategia.BOLA_DE_NIEVE, 20, "1005000", 3)))
                .isEqualTo(Estrategia.BOLA_DE_NIEVE);
        assertThat(ServicioPlanDePago.recomendar(avalancha, resultado(Estrategia.BOLA_DE_NIEVE, 21, "1200000", 3)))
                .isEqualTo(Estrategia.AVALANCHA);
        assertThat(ServicioPlanDePago.recomendar(avalancha, resultado(Estrategia.BOLA_DE_NIEVE, 20, "1000000", 8)))
                .isEqualTo(Estrategia.AVALANCHA);
    }
}
