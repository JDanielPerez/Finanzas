package com.GestionDinero.finanzas.tasacambio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** TRM (pesos por dólar) vigente desde una fecha. Dato de referencia, no pertenece a un usuario. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tasas_cambio")
public class TasaCambio {

    @Id
    @Column(name = "vigencia_desde")
    private LocalDate vigenciaDesde;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(name = "obtenida_en", nullable = false)
    private Instant obtenidaEn;
}
