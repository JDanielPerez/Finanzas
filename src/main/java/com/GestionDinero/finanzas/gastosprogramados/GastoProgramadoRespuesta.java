package com.GestionDinero.finanzas.gastosprogramados;

import com.GestionDinero.finanzas.cuentas.TipoCuenta;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Gasto programado con nombres de categoría y cuenta y valores calculados: estado, días que faltan
 * para el próximo pago (negativo si está vencido) y su equivalente mensual.
 */
public record GastoProgramadoRespuesta(
        Long id,
        String nombre,
        BigDecimal monto,
        String moneda,
        boolean montoEstimado,
        Long categoriaId,
        String categoriaNombre,
        Long cuentaId,
        String cuentaNombre,
        TipoCuenta cuentaTipo,
        Frecuencia frecuencia,
        int diaPago,
        LocalDate proximaFecha,
        LocalDate fechaFin,
        boolean activo,
        EstadoProgramado estado,
        Long diasParaPago,
        BigDecimal equivalenteMensual) {

    static final int DIAS_PROXIMO = 7;

    static GastoProgramadoRespuesta de(GastoProgramado g, LocalDate hoy) {
        Long dias = g.getProximaFecha() == null ? null : ChronoUnit.DAYS.between(hoy, g.getProximaFecha());
        EstadoProgramado estado;
        if (!g.isActivo()) {
            estado = EstadoProgramado.INACTIVO;
        } else if (dias == null) {
            estado = EstadoProgramado.TERMINADO;
        } else if (dias < 0) {
            estado = EstadoProgramado.VENCIDO;
        } else if (dias <= DIAS_PROXIMO) {
            estado = EstadoProgramado.PROXIMO;
        } else {
            estado = EstadoProgramado.AL_DIA;
        }
        return new GastoProgramadoRespuesta(g.getId(), g.getNombre(), g.getMonto(), g.getMoneda(), g.isMontoEstimado(),
                g.getCategoria().getId(), g.getCategoria().getNombre(),
                g.getCuenta().getId(), g.getCuenta().getNombre(), g.getCuenta().getTipo(),
                g.getFrecuencia(), g.getDiaPago(), g.getProximaFecha(), g.getFechaFin(), g.isActivo(),
                estado, dias, g.getFrecuencia().mensual(g.getMonto()));
    }
}
