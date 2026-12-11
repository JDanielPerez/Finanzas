package com.GestionDinero.finanzas.gastos;

import java.time.YearMonth;

/** Filtros del listado y los totales; cualquiera puede ser null. */
public record FiltroGastos(YearMonth mes, Long categoriaId, Long cuentaId) {
}
