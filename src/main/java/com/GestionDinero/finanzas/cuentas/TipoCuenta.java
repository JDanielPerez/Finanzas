package com.GestionDinero.finanzas.cuentas;

public enum TipoCuenta {
    AHORROS(false),
    TARJETA_CREDITO(true),
    CDT(false),
    FIDUCUENTA(false),
    BROKER(false);

    /** true si el saldo es una deuda (resta del patrimonio). */
    private final boolean pasivo;

    TipoCuenta(boolean pasivo) {
        this.pasivo = pasivo;
    }

    public boolean esPasivo() {
        return pasivo;
    }
}
