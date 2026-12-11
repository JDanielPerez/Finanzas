package com.GestionDinero.finanzas.ingresos;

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
@Table(name = "ingresos")
public class Ingreso extends EntidadDeUsuario {

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal monto;

    @Column(length = 160)
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false)
    private Cuenta cuenta;

    /** true si el monto se sumó al saldo de la cuenta. */
    @Column(name = "afecta_saldo", nullable = false)
    private boolean afectaSaldo = true;
}
