package com.GestionDinero.finanzas.deudas;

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

/** Préstamo o crédito del usuario. Ver la migración V8 para el significado de cada columna. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "deudas")
public class Deuda extends EntidadDeUsuario {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoDeuda tipo;

    @Column(nullable = false, length = 80)
    private String nombre;

    /** Banco, entidad o persona a quien se le debe. */
    @Column(length = 80)
    private String acreedor;

    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String moneda = "COP";

    @Column(name = "monto_inicial", precision = 19, scale = 2)
    private BigDecimal montoInicial;

    /** Capital que se debe hoy. */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal saldo;

    /** Tasa efectiva anual en porcentaje (0 = sin intereses). */
    @Column(name = "tasa_ea", nullable = false, precision = 7, scale = 2)
    private BigDecimal tasaEa = BigDecimal.ZERO;

    /** Cuota mensual total (incluye cargos); null = sin cuota fija. */
    @Column(precision = 19, scale = 2)
    private BigDecimal cuota;

    /** Seguros y otros cargos incluidos en la cuota (no bajan el capital). */
    @Column(name = "cargos_mensuales", precision = 19, scale = 2)
    private BigDecimal cargosMensuales;

    /** Día de referencia de la cuota (1-31), tomado de la próxima cuota digitada. */
    @Column(name = "dia_pago", columnDefinition = "tinyint")
    private Integer diaPago;

    @Column(name = "proxima_cuota")
    private LocalDate proximaCuota;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "plazo_meses", columnDefinition = "smallint")
    private Integer plazoMeses;

    /** Cuenta con que se paga por defecto. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cuenta_id")
    private Cuenta cuenta;

    /** Categoría de gastos con que se registra el pago por defecto. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @Column(length = 255)
    private String notas;

    BigDecimal cargos() {
        return cargosMensuales == null ? BigDecimal.ZERO : cargosMensuales;
    }

    boolean saldada() {
        return saldo.signum() == 0;
    }

    /** Pasa la próxima cuota al mes siguiente respetando el día de referencia (31 → 28 feb → 31 mar). */
    void avanzarCuota() {
        if (proximaCuota == null) {
            return;
        }
        LocalDate mes = proximaCuota.plusMonths(1);
        int dia = diaPago == null ? proximaCuota.getDayOfMonth() : diaPago;
        proximaCuota = mes.withDayOfMonth(Math.min(dia, mes.lengthOfMonth()));
    }
}
