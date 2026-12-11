/**
 * Deudas (préstamos y créditos) y la recomendación de orden de pago.
 *
 * <ul>
 *   <li>Una deuda guarda el capital que se debe hoy, la tasa E.A., la cuota (con seguros) y la próxima
 *       fecha de pago. Los valores proyectados (cuotas restantes, fecha fin, intereses que faltan) se
 *       calculan con cuota fija; el extracto del banco manda.</li>
 *   <li>Pagos ({@link com.GestionDinero.finanzas.deudas.AbonoDeuda}): cuota o abono extra a capital.
 *       Solo el capital baja el saldo. Si se indica la cuenta con que se pagó, se crea un gasto por el
 *       total (módulo {@code gastos}) marcado con la deuda; ese gasto solo se corrige deshaciendo el pago.</li>
 *   <li>Las tarjetas de crédito no se duplican aquí: su deuda vive en {@code cuentas} y el plan de pago
 *       las lee de allá.</li>
 *   <li>Plan de pago ({@link com.GestionDinero.finanzas.deudas.ServicioPlanDePago}): avalancha vs bola de
 *       nieve vs solo mínimos con el mismo pago mensual.</li>
 * </ul>
 */
package com.GestionDinero.finanzas.deudas;
