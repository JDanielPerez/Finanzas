package com.GestionDinero.finanzas.presupuestos;

/**
 * Resultado de copiar presupuestos: {@code copiados} creados en el mes destino y {@code omitidos}
 * porque la categoría ya tenía presupuesto ese mes o está inactiva.
 */
public record ResultadoCopia(int copiados, int omitidos) {
}
