package com.GestionDinero.finanzas.cuentas;

import java.math.BigDecimal;

/**
 * Totales de las cuentas activas en una moneda: activos (todo lo que no es deuda),
 * pasivos (deuda de tarjetas) y neto = activos − pasivos.
 */
public record ResumenCuentas(String moneda, BigDecimal activos, BigDecimal pasivos, BigDecimal neto) {
}
