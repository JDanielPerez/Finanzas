package com.GestionDinero.finanzas.cuentas;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CuentaRespuestaTest {

    @Test
    void proximaFechaUsaEsteMesSiNoHaPasado() {
        assertEquals(LocalDate.of(2026, 12, 15), CuentaRespuesta.proximaFecha(LocalDate.of(2026, 12, 9), 15));
        assertEquals(LocalDate.of(2026, 12, 9), CuentaRespuesta.proximaFecha(LocalDate.of(2026, 12, 9), 9));
    }

    @Test
    void proximaFechaPasaAlMesSiguienteYAjustaMesesCortos() {
        assertEquals(LocalDate.of(2027, 1, 5), CuentaRespuesta.proximaFecha(LocalDate.of(2026, 12, 9), 5));
        assertEquals(LocalDate.of(2027, 2, 28), CuentaRespuesta.proximaFecha(LocalDate.of(2027, 2, 1), 31));
    }

    @Test
    void interesCompuestoSobreTasaEfectivaAnual() {
        assertEquals(new BigDecimal("1000000.00"),
                CuentaRespuesta.interesCompuesto(new BigDecimal("10000000"), new BigDecimal("10"), 365));
        // 180 días al 12 % E.A.: 10.000.000 × (1,12^(180/365) − 1)
        assertEquals(new BigDecimal("574793.65"),
                CuentaRespuesta.interesCompuesto(new BigDecimal("10000000"), new BigDecimal("12"), 180));
    }
}
