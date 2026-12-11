package com.GestionDinero.finanzas.gastosprogramados;

/** Estado calculado de un gasto programado frente a la fecha de hoy. */
public enum EstadoProgramado {
    /** La próxima fecha ya pasó y no se ha registrado el pago. */
    VENCIDO,
    /** Toca pagar hoy o en los próximos {@value GastoProgramadoRespuesta#DIAS_PROXIMO} días. */
    PROXIMO,
    /** Pago más adelante. */
    AL_DIA,
    /** Ya no quedan pagos (se pasó de la fecha fin). */
    TERMINADO,
    /** Pausado por el usuario. */
    INACTIVO
}
