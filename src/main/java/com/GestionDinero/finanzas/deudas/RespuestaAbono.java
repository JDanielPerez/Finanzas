package com.GestionDinero.finanzas.deudas;

/** Resultado de registrar un pago: el pago y la deuda con su nuevo saldo y próxima cuota. */
public record RespuestaAbono(AbonoRespuesta abono, DeudaRespuesta deuda) {
}
