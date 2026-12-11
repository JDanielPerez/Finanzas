package com.GestionDinero.finanzas.deudas;

public enum TipoAbono {
    /** Pago de la cuota del mes: se reparte en cargos, intereses y capital, y la próxima cuota avanza un mes. */
    CUOTA,
    /** Pago extra que va todo a capital; la próxima cuota no cambia de fecha. */
    ABONO_CAPITAL
}
