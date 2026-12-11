/**
 * Ingresos del usuario, clasificados por categoría (tipo INGRESO) y con una cuenta destino.
 *
 * <p>Regla de saldo: un ingreso con {@code afectaSaldo = true} suma su monto al saldo de la
 * cuenta destino; al editarlo se revierte el efecto anterior y se aplica el nuevo, y al
 * eliminarlo se resta. Con {@code afectaSaldo = false} solo queda registrado (útil para
 * cargar ingresos pasados que ya están en el saldo digitado a mano). Solo se aceptan cuentas
 * de ahorros, fiducuentas y brokers como destino. Ver {@link com.GestionDinero.finanzas.ingresos.ServicioIngresos}.</p>
 */
package com.GestionDinero.finanzas.ingresos;
