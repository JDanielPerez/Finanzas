package com.GestionDinero.finanzas.presupuestos;

import com.GestionDinero.finanzas.categorias.Categoria;
import com.GestionDinero.finanzas.comun.persistencia.EntidadDeUsuario;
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
import java.time.YearMonth;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "presupuestos")
public class Presupuesto extends EntidadDeUsuario {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    /** Primer día del mes del presupuesto. Usar {@link #getMesAnio()} / {@link #setMesAnio(YearMonth)}. */
    @Column(nullable = false)
    private LocalDate mes;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal monto;

    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String moneda;

    public YearMonth getMesAnio() {
        return YearMonth.from(mes);
    }

    public void setMesAnio(YearMonth mesAnio) {
        this.mes = mesAnio.atDay(1);
    }
}
