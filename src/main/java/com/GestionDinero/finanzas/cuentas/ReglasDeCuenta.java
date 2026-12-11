package com.GestionDinero.finanzas.cuentas;

import com.GestionDinero.finanzas.comun.web.DatosInvalidosException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Reglas propias de cada tipo de cuenta sobre qué campos se exigen o se permiten. */
final class ReglasDeCuenta {

    private ReglasDeCuenta() {
    }

    static void validar(SolicitudCuenta s) {
        Map<String, String> errores = new LinkedHashMap<>();
        boolean esTarjeta = s.tipo() == TipoCuenta.TARJETA_CREDITO;
        boolean esCdt = s.tipo() == TipoCuenta.CDT;

        if (esTarjeta) {
            requerido(errores, "cupo", s.cupo());
            requerido(errores, "diaCorte", s.diaCorte());
            requerido(errores, "diaPago", s.diaPago());
            if (s.deudaUsd() != null && "USD".equals(s.moneda())) {
                errores.put("deudaUsd", "en una tarjeta en dólares la deuda va en el saldo");
            }
        } else {
            noAplica(errores, "deudaUsd", s.deudaUsd());
            noAplica(errores, "cupo", s.cupo());
            noAplica(errores, "diaCorte", s.diaCorte());
            noAplica(errores, "diaPago", s.diaPago());
        }

        if (esCdt) {
            requerido(errores, "tasaEa", s.tasaEa());
            requerido(errores, "fechaApertura", s.fechaApertura());
            requerido(errores, "fechaVencimiento", s.fechaVencimiento());
            if (s.fechaApertura() != null && s.fechaVencimiento() != null
                    && !s.fechaVencimiento().isAfter(s.fechaApertura())) {
                errores.put("fechaVencimiento", "debe ser posterior a la fecha de apertura");
            }
            if (s.saldo() != null && s.saldo().signum() == 0) {
                errores.put("saldo", "el monto del CDT debe ser mayor que 0");
            }
        } else {
            noAplica(errores, "fechaApertura", s.fechaApertura());
            noAplica(errores, "fechaVencimiento", s.fechaVencimiento());
        }

        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
    }

    private static void requerido(Map<String, String> errores, String campo, Object valor) {
        if (valor == null) {
            errores.put(campo, "es obligatorio para este tipo de cuenta");
        }
    }

    private static void noAplica(Map<String, String> errores, String campo, Object valor) {
        if (valor != null) {
            errores.put(campo, "no aplica para este tipo de cuenta");
        }
    }
}
