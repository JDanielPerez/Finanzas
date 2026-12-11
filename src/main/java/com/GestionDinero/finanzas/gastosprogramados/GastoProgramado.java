package com.GestionDinero.finanzas.gastosprogramados;

import com.GestionDinero.finanzas.categorias.Categoria;
import com.GestionDinero.finanzas.comun.persistencia.EntidadDeUsuario;
import com.GestionDinero.finanzas.cuentas.Cuenta;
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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "gastos_programados")
public class GastoProgramado extends EntidadDeUsuario {

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal monto;

    /** Moneda del pago: la de la cuenta, o USD en una tarjeta de crédito en pesos. */
    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String moneda;

    /** true si el monto es aproximado (cambia cada periodo, p. ej. servicios públicos). */
    @Column(name = "monto_estimado", nullable = false)
    private boolean montoEstimado;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false)
    private Cuenta cuenta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Frecuencia frecuencia;

    /** Día del mes de referencia (1-31) para las frecuencias por meses. */
    @Column(name = "dia_pago", nullable = false, columnDefinition = "tinyint")
    private Integer diaPago;

    /** null = ya no quedan pagos (se pasó de {@code fechaFin}). */
    @Column(name = "proxima_fecha")
    private LocalDate proximaFecha;

    /** Último día en que puede caer un pago (opcional), p. ej. el fin de un contrato o la última cuota. */
    @Column(name = "fecha_fin")
    private LocalDate fechaFin;

    @Column(nullable = false)
    private boolean activo = true;

    /** Pasa la próxima fecha al periodo siguiente; si se pasa de la fecha fin, ya no quedan pagos. */
    void avanzar() {
        LocalDate siguiente = frecuencia.siguiente(proximaFecha, diaPago);
        proximaFecha = fechaFin != null && siguiente.isAfter(fechaFin) ? null : siguiente;
    }
}
