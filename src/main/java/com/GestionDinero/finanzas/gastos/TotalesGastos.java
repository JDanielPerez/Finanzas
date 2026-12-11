package com.GestionDinero.finanzas.gastos;

import java.math.BigDecimal;
import java.util.List;

/**
 * Totales de los gastos que cumplen los filtros, por moneda del gasto y, dentro de cada moneda,
 * por categoría (de mayor a menor).
 */
public record TotalesGastos(String moneda, BigDecimal total, long cantidad, List<PorCategoria> porCategoria) {

    public record PorCategoria(Long categoriaId, String categoriaNombre, BigDecimal total, long cantidad) {
    }
}
