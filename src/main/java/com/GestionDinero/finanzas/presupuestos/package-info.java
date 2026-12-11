/**
 * Presupuestos mensuales por categoría de gastos y su seguimiento contra los gastos reales.
 *
 * <ul>
 *   <li>Un presupuesto es un monto para una categoría (tipo GASTO) en un mes. Hay uno como máximo por
 *       categoría y mes; para repetir los del mes anterior se copian ({@code POST /api/presupuestos/copiar}).</li>
 *   <li>Lo gastado son los gastos de la categoría en ese mes, incluidos los pagos de gastos programados y
 *       de deudas (son gastos). Los gastos en la otra moneda (COP/USD) se convierten con la TRM del día;
 *       si no hay TRM no se cuentan y la respuesta lo indica.</li>
 *   <li>Las transferencias no son gastos y no afectan los presupuestos.</li>
 *   <li>El seguimiento del mes también muestra los gastos de categorías sin presupuesto.</li>
 * </ul>
 */
package com.GestionDinero.finanzas.presupuestos;
