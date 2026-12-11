package com.GestionDinero.finanzas.deudas;

import com.GestionDinero.finanzas.comun.persistencia.EntidadDeUsuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Un pago a una deuda: monto = capital + intereses + cargos; solo el capital baja el saldo. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "abonos_deuda")
public class AbonoDeuda extends EntidadDeUsuario {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deuda_id", nullable = false, updatable = false)
    private Deuda deuda;

    @Column(nullable = false)
    private LocalDate fecha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoAbono tipo;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal monto;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal capital;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal intereses;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal cargos;

    /** Saldo de la deuda antes del pago (el saldo después es este menos el capital). */
    @Column(name = "saldo_anterior", nullable = false, precision = 19, scale = 2)
    private BigDecimal saldoAnterior;

    /** Para deshacer: la próxima cuota y la cuota antes del pago. */
    @Column(name = "proxima_cuota_anterior")
    private LocalDate proximaCuotaAnterior;

    @Column(name = "cuota_anterior", precision = 19, scale = 2)
    private BigDecimal cuotaAnterior;

    /** Gasto creado en la cuenta con que se pagó; null si el pago no se descontó de ninguna cuenta. */
    @Column(name = "gasto_id")
    private Long gastoId;

    /** Transferencia que hizo este pago (módulo transferencias); null si se registró desde Deudas. */
    @Column(name = "transferencia_id")
    private Long transferenciaId;
}
