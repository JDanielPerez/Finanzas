package com.GestionDinero.finanzas.gastosprogramados;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class FrecuenciaTest {

    @Test
    void mensualConservaElDiaDeReferenciaEnMesesCortos() {
        LocalDate feb = Frecuencia.MENSUAL.siguiente(LocalDate.of(2026, 1, 31), 31);
        assertThat(feb).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(Frecuencia.MENSUAL.siguiente(feb, 31)).isEqualTo(LocalDate.of(2026, 3, 31));
        assertThat(Frecuencia.MENSUAL.siguiente(LocalDate.of(2028, 1, 30), 30)).isEqualTo(LocalDate.of(2028, 2, 29));
    }

    @Test
    void otrasFrecuencias() {
        LocalDate base = LocalDate.of(2026, 12, 15);
        assertThat(Frecuencia.SEMANAL.siguiente(base, 15)).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(Frecuencia.BIMESTRAL.siguiente(base, 15)).isEqualTo(LocalDate.of(2027, 2, 15));
        assertThat(Frecuencia.TRIMESTRAL.siguiente(base, 15)).isEqualTo(LocalDate.of(2027, 3, 15));
        assertThat(Frecuencia.SEMESTRAL.siguiente(base, 15)).isEqualTo(LocalDate.of(2027, 6, 15));
        assertThat(Frecuencia.ANUAL.siguiente(LocalDate.of(2028, 2, 29), 29)).isEqualTo(LocalDate.of(2029, 2, 28));
    }

    @Test
    void equivalenteMensual() {
        assertThat(Frecuencia.MENSUAL.mensual(new BigDecimal("100000.00"))).isEqualByComparingTo("100000.00");
        assertThat(Frecuencia.ANUAL.mensual(new BigDecimal("1200000"))).isEqualByComparingTo("100000.00");
        assertThat(Frecuencia.SEMANAL.mensual(new BigDecimal("30000"))).isEqualByComparingTo("130000.00");
        assertThat(Frecuencia.TRIMESTRAL.mensual(new BigDecimal("100"))).isEqualByComparingTo("33.33");
    }
}
