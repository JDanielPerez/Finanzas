package com.GestionDinero.finanzas.gastosprogramados;

import com.GestionDinero.finanzas.gastos.GastoRespuesta;

/** Resultado de registrar un pago: el gasto creado y el programado con su nueva próxima fecha. */
public record RespuestaPago(GastoRespuesta gasto, GastoProgramadoRespuesta programado) {
}
