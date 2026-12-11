/**
 * Gastos casuales del usuario, clasificados por categoría (tipo GASTO) y pagados con una cuenta.
 * Los gastos programados o periódicos van en {@code gastosprogramados}; cada pago que se registra
 * de uno de ellos es un gasto normal con {@code gastoProgramadoId}.
 *
 * <p>Reglas de saldo (con {@code afectaSaldo = true}; ver {@link com.GestionDinero.finanzas.gastos.ServicioGastos}):</p>
 * <ul>
 *   <li>Ahorros o fiducuenta: el monto se resta del saldo. La moneda es la de la cuenta.</li>
 *   <li>Tarjeta de crédito: el monto aumenta la deuda en la moneda del gasto. En una tarjeta en
 *       pesos, un gasto en COP suma a la deuda en pesos ({@code saldo}) y uno en USD a la deuda en
 *       dólares ({@code deudaUsd}), que el disponible descuenta con la TRM oficial.</li>
 * </ul>
 * <p>Al editar se revierte el efecto anterior y se aplica el nuevo; al eliminar se revierte.
 * CDT y brokers no pagan gastos.</p>
 */
package com.GestionDinero.finanzas.gastos;
