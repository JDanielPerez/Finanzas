package com.GestionDinero.finanzas.ingresos;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Ingreso con los nombres de su categoría y cuenta, y la moneda (la de la cuenta). */
public record IngresoRespuesta(
        Long id,
        LocalDate fecha,
        BigDecimal monto,
        String moneda,
        String descripcion,
        Long categoriaId,
        String categoriaNombre,
        Long cuentaId,
        String cuentaNombre,
        boolean afectaSaldo) {

    public static IngresoRespuesta de(Ingreso i) {
        return new IngresoRespuesta(i.getId(), i.getFecha(), i.getMonto(), i.getCuenta().getMoneda(),
                i.getDescripcion(), i.getCategoria().getId(), i.getCategoria().getNombre(),
                i.getCuenta().getId(), i.getCuenta().getNombre(), i.isAfectaSaldo());
    }
}
