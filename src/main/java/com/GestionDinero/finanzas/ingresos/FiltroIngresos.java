package com.GestionDinero.finanzas.ingresos;

import java.time.YearMonth;

/** Filtros del listado y los totales; cualquiera puede ser null. */
public record FiltroIngresos(YearMonth mes, Long categoriaId, Long cuentaId) {
}
