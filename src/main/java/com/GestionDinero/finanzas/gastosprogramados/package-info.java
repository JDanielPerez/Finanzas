/**
 * Gastos programados o periódicos (arriendo, servicios, suscripciones, cuotas).
 *
 * <p>Un gasto programado es una plantilla: nombre, monto (fijo o estimado), moneda, categoría, cuenta
 * con que se paga, frecuencia y próxima fecha de pago. No mueve dinero por sí solo. Cuando el usuario
 * <em>registra el pago</em> se crea un gasto normal (módulo {@code gastos}, con sus reglas de saldo y
 * deuda) enlazado por {@code gastoProgramadoId}, y la próxima fecha avanza un periodo. Si un periodo no
 * se paga, se puede <em>omitir</em> (avanza sin crear gasto).</p>
 *
 * <p>No hay generación automática: el pago real puede variar en monto, fecha o cuenta, y un gasto
 * creado solo descontaría saldo que quizá no ha salido. La app avisa (vencidos y próximos en el
 * resumen) y el usuario confirma con un toque.</p>
 */
package com.GestionDinero.finanzas.gastosprogramados;
