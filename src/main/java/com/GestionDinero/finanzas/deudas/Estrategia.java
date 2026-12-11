package com.GestionDinero.finanzas.deudas;

/** Cómo se reparte el dinero extra (lo que sobra después de los pagos mínimos) entre las deudas. */
public enum Estrategia {
    /** Primero la de tasa más alta: paga menos intereses en total. */
    AVALANCHA,
    /** Primero la de saldo más pequeño: se eliminan deudas antes y motiva más. */
    BOLA_DE_NIEVE,
    /** Referencia: pagar solo los mínimos, sin extra y sin reinvertir lo que se libera. */
    SOLO_MINIMOS
}
