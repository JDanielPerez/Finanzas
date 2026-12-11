package com.GestionDinero.finanzas.deudas;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Pago a una deuda; {@code saldoDespues} = saldo anterior − capital. */
public record AbonoRespuesta(
        Long id,
        Long deudaId,
        LocalDate fecha,
        TipoAbono tipo,
        BigDecimal monto,
        BigDecimal capital,
        BigDecimal intereses,
        BigDecimal cargos,
        BigDecimal saldoAnterior,
        BigDecimal saldoDespues,
        Long gastoId,
        /** Si el pago se hizo con una transferencia: se corrige desde Transferencias. */
        Long transferenciaId) {

    static AbonoRespuesta de(AbonoDeuda a) {
        return new AbonoRespuesta(a.getId(), a.getDeuda().getId(), a.getFecha(), a.getTipo(), a.getMonto(),
                a.getCapital(), a.getIntereses(), a.getCargos(), a.getSaldoAnterior(),
                a.getSaldoAnterior().subtract(a.getCapital()), a.getGastoId(), a.getTransferenciaId());
    }
}
