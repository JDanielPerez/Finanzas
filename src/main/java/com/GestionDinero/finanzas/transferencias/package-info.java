/**
 * Transferencias: dinero que se mueve entre productos del mismo usuario. No son ingresos ni gastos, así
 * que no cuentan en reportes ni presupuestos; solo cambian saldos.
 *
 * <p>Casos típicos:</p>
 * <ul>
 *   <li>Ahorros → fiducuenta, CDT o broker: resta de una cuenta y suma a la otra.</li>
 *   <li>Pago de tarjeta de crédito: baja la deuda en pesos o, en una tarjeta en pesos, la deuda en dólares.
 *       Si la cuenta origen está en pesos y se paga la deuda en dólares, se indica cuánto llega en USD
 *       ({@code montoDestino}) y la TRM queda calculada.</li>
 *   <li>Cuota o abono de un préstamo del módulo deudas: se registra como pago de la deuda (sin gasto) y
 *       solo se corrige editando o eliminando la transferencia.</li>
 * </ul>
 * <p>Reglas en {@link com.GestionDinero.finanzas.transferencias.ServicioTransferencias}.</p>
 */
package com.GestionDinero.finanzas.transferencias;
