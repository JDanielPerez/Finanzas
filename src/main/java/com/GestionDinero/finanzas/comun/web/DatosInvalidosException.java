package com.GestionDinero.finanzas.comun.web;

import java.util.Map;

/** Error de reglas de negocio sobre campos concretos; se responde 400 con el mapa "campos". */
public class DatosInvalidosException extends RuntimeException {

    private final Map<String, String> campos;

    public DatosInvalidosException(Map<String, String> campos) {
        super("Datos inválidos");
        this.campos = Map.copyOf(campos);
    }

    public Map<String, String> getCampos() {
        return campos;
    }
}
