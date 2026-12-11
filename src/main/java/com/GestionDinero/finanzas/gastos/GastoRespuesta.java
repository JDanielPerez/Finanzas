package com.GestionDinero.finanzas.gastos;

import com.GestionDinero.finanzas.cuentas.TipoCuenta;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Gasto con los nombres de su categoría y cuenta, el tipo de cuenta con que se pagó y,
 * si vino de un gasto programado o es el pago de una deuda, su id. */
public record GastoRespuesta(
        Long id,
        LocalDate fecha,
        BigDecimal monto,
        String moneda,
        String descripcion,
        Long categoriaId,
        String categoriaNombre,
        Long cuentaId,
        String cuentaNombre,
        TipoCuenta cuentaTipo,
        boolean afectaSaldo,
        Long gastoProgramadoId,
        Long deudaId) {

    public static GastoRespuesta de(Gasto g) {
        return new GastoRespuesta(g.getId(), g.getFecha(), g.getMonto(), g.getMoneda(), g.getDescripcion(),
                g.getCategoria().getId(), g.getCategoria().getNombre(),
                g.getCuenta().getId(), g.getCuenta().getNombre(), g.getCuenta().getTipo(), g.isAfectaSaldo(),
                g.getGastoProgramadoId(), g.getDeudaId());
    }
}
