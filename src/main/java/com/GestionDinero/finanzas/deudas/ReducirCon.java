package com.GestionDinero.finanzas.deudas;

/** Qué hacer con un abono extra a capital (en Colombia el deudor puede elegir). */
public enum ReducirCon {
    /** La cuota sigue igual y la deuda se termina antes. */
    PLAZO,
    /** Se termina en la misma fecha con una cuota menor. */
    CUOTA
}
