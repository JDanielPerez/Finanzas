package com.GestionDinero.finanzas.ingresos;

import java.math.BigDecimal;
import java.util.List;

/**
 * Totales de los ingresos que cumplen los filtros, por moneda y, dentro de cada moneda,
 * por categoría (de mayor a menor).
 */
public record TotalesIngresos(String moneda, BigDecimal total, long cantidad, List<PorCategoria> porCategoria) {

    public record PorCategoria(Long categoriaId, String categoriaNombre, BigDecimal total, long cantidad) {
    }
}
