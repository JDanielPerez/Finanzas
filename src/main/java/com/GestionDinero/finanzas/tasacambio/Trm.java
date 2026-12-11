package com.GestionDinero.finanzas.tasacambio;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Pesos colombianos por dólar, vigente desde {@code fecha}. */
public record Trm(BigDecimal valor, LocalDate fecha) {
}
