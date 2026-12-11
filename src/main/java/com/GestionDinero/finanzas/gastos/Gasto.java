package com.GestionDinero.finanzas.gastos;

import com.GestionDinero.finanzas.categorias.Categoria;
import com.GestionDinero.finanzas.comun.persistencia.EntidadDeUsuario;
import com.GestionDinero.finanzas.cuentas.Cuenta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "gastos")
public class Gasto extends EntidadDeUsuario {

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal monto;

    /** Moneda del gasto: la de la cuenta, o USD en una tarjeta de crédito en pesos. */
    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String moneda;

    @Column(length = 160)
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false)
    private Cuenta cuenta;

    /** Gasto programado del que salió este gasto ("registrar pago"); null si es un gasto casual. */
    @Column(name = "gasto_programado_id")
    private Long gastoProgramadoId;

    /** Deuda de la que este gasto es un pago (módulo deudas); null si no lo es. Solo se edita desde Deudas. */
    @Column(name = "deuda_id")
    private Long deudaId;

    /** true si el monto se aplicó a la cuenta (restado del saldo o sumado a la deuda de la tarjeta). */
    @Column(name = "afecta_saldo", nullable = false)
    private boolean afectaSaldo = true;
}
