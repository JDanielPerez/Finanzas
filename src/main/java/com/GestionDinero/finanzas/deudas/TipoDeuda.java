package com.GestionDinero.finanzas.deudas;

/** Clase de préstamo o crédito. Las tarjetas de crédito no son deudas de este módulo: viven en cuentas. */
public enum TipoDeuda {
    LIBRE_INVERSION,
    HIPOTECARIO,
    VEHICULO,
    LIBRANZA,
    EDUCATIVO,
    /** Préstamo de una persona (familiar, amigo...), a menudo sin intereses ni cuota fija. */
    PERSONAL,
    OTRO
}
