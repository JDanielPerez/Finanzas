package com.GestionDinero.finanzas.transferencias;

import com.GestionDinero.finanzas.comun.persistencia.EntidadDeUsuario;
import com.GestionDinero.finanzas.cuentas.Cuenta;
import com.GestionDinero.finanzas.deudas.Deuda;
import com.GestionDinero.finanzas.deudas.TipoAbono;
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

/**
 * Dinero que sale de una cuenta y llega a otra cuenta o a una deuda. Ver la migración V9 para el
 * significado de cada columna y {@link ServicioTransferencias} para su efecto en los saldos.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transferencias")
public class Transferencia extends EntidadDeUsuario {

    @Column(nullable = false)
    private LocalDate fecha;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_origen_id", nullable = false)
    private Cuenta cuentaOrigen;

    /** Lo que sale de la cuenta origen, en su moneda. */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal monto;

    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String moneda;

    /** Cuenta destino; null si el destino es una deuda. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cuenta_destino_id")
    private Cuenta cuentaDestino;

    /** Deuda destino (se registra como pago); null si el destino es una cuenta o si la deuda se eliminó. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deuda_id")
    private Deuda deuda;

    /** Moneda en que llega: la de la cuenta destino (en una tarjeta en pesos, COP o USD) o la de la deuda. */
    @Column(name = "moneda_destino", nullable = false, length = 3, columnDefinition = "char(3)")
    private String monedaDestino;

    /** Lo que llega al destino, en {@code monedaDestino}. Igual a {@code monto} si las monedas coinciden. */
    @Column(name = "monto_destino", nullable = false, precision = 19, scale = 2)
    private BigDecimal montoDestino;

    /** Pesos por dólar cuando se cambia entre COP y USD; null si no hay cambio de moneda. */
    @Column(precision = 19, scale = 2)
    private BigDecimal trm;

    /** Solo si el destino es una deuda: cuota del mes o abono extra a capital. */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_abono", length = 20)
    private TipoAbono tipoAbono;

    @Column(length = 160)
    private String descripcion;
}
