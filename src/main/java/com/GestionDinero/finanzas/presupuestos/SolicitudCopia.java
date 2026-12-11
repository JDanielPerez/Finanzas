package com.GestionDinero.finanzas.presupuestos;

import jakarta.validation.constraints.NotNull;

import java.time.YearMonth;

/** Copiar los presupuestos del mes {@code desde} al mes {@code hacia} (AAAA-MM). */
public record SolicitudCopia(@NotNull YearMonth desde, @NotNull YearMonth hacia) {
}
