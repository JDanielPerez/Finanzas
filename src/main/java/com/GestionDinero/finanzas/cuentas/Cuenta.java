package com.GestionDinero.finanzas.cuentas;

import com.GestionDinero.finanzas.comun.persistencia.EntidadDeUsuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Producto financiero del usuario. Los campos de tarjeta (cupo, días) y de CDT
 * (fechas) solo se llenan para ese tipo; ver {@link ReglasDeCuenta}.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "cuentas")
public class Cuenta extends EntidadDeUsuario {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private TipoCuenta tipo;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(length = 80)
    private String entidad;

    @Column(name = "ultimos_digitos", length = 4)
    private String ultimosDigitos;

    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String moneda = "COP";

    /** En tarjetas de crédito es la deuda actual. */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal saldo = BigDecimal.ZERO;

    /** Solo tarjetas de crédito: deuda en dólares, aparte de la deuda en pesos ({@code saldo}). */
    @Column(name = "deuda_usd", precision = 19, scale = 2)
    private BigDecimal deudaUsd;

    /** Tasa efectiva anual en porcentaje (11.5 = 11,5 % E.A.). */
    @Column(name = "tasa_ea", precision = 7, scale = 2)
    private BigDecimal tasaEa;

    @Column(precision = 19, scale = 2)
    private BigDecimal cupo;

    @Column(name = "dia_corte", columnDefinition = "tinyint")
    private Integer diaCorte;

    @Column(name = "dia_pago", columnDefinition = "tinyint")
    private Integer diaPago;

    @Column(name = "fecha_apertura")
    private LocalDate fechaApertura;

    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

    @Column(nullable = false)
    private boolean activa = true;
}
