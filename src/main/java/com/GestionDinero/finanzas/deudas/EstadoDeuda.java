package com.GestionDinero.finanzas.deudas;

/** Estado calculado de una deuda frente a la fecha de hoy. */
public enum EstadoDeuda {
    /** La fecha de la próxima cuota ya pasó y no se ha registrado el pago. */
    VENCIDA,
    /** La cuota toca hoy o en los próximos {@value DeudaRespuesta#DIAS_PROXIMA} días. */
    PROXIMA,
    AL_DIA,
    /** Sin cuota o sin fecha de pago (p. ej. préstamo personal que se paga cuando se puede). */
    SIN_FECHA,
    /** Saldo en cero. */
    SALDADA
}
