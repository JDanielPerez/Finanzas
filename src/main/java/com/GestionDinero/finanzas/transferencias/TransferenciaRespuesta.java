package com.GestionDinero.finanzas.transferencias;

import com.GestionDinero.finanzas.cuentas.Cuenta;
import com.GestionDinero.finanzas.cuentas.TipoCuenta;
import com.GestionDinero.finanzas.deudas.TipoAbono;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Transferencia con los nombres de sus cuentas o deuda. Si el destino era una deuda que se eliminó,
 * {@code cuentaDestinoId} y {@code deudaId} vienen en null.
 */
public record TransferenciaRespuesta(
        Long id,
        LocalDate fecha,
        Long cuentaOrigenId,
        String cuentaOrigenNombre,
        TipoCuenta cuentaOrigenTipo,
        BigDecimal monto,
        String moneda,
        Long cuentaDestinoId,
        String cuentaDestinoNombre,
        TipoCuenta cuentaDestinoTipo,
        Long deudaId,
        String deudaNombre,
        BigDecimal montoDestino,
        String monedaDestino,
        BigDecimal trm,
        TipoAbono tipoAbono,
        String descripcion) {

    static TransferenciaRespuesta de(Transferencia t) {
        Cuenta o = t.getCuentaOrigen();
        Cuenta d = t.getCuentaDestino();
        return new TransferenciaRespuesta(t.getId(), t.getFecha(),
                o.getId(), o.getNombre(), o.getTipo(), t.getMonto(), t.getMoneda(),
                d == null ? null : d.getId(), d == null ? null : d.getNombre(), d == null ? null : d.getTipo(),
                t.getDeuda() == null ? null : t.getDeuda().getId(), t.getDeuda() == null ? null : t.getDeuda().getNombre(),
                t.getMontoDestino(), t.getMonedaDestino(), t.getTrm(), t.getTipoAbono(), t.getDescripcion());
    }
}
