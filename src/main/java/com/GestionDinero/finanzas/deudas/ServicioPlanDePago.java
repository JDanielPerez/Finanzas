package com.GestionDinero.finanzas.deudas;

import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
import com.GestionDinero.finanzas.comun.web.DatosInvalidosException;
import com.GestionDinero.finanzas.cuentas.Cuenta;
import com.GestionDinero.finanzas.cuentas.CuentaRepositorio;
import com.GestionDinero.finanzas.cuentas.TipoCuenta;
import com.GestionDinero.finanzas.tasacambio.ServicioTrm;
import com.GestionDinero.finanzas.tasacambio.Trm;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Recomendación de pago: arma la lista de deudas (préstamos de este módulo y, si se pide, las tarjetas de
 * crédito de Cuentas, sin copiarlas) y simula avalancha, bola de nieve y solo mínimos con el mismo pago
 * mensual. Todo en pesos; lo que está en dólares se convierte con la TRM.
 */
@Service
@RequiredArgsConstructor
public class ServicioPlanDePago {

    static final String COP = "COP";
    static final String USD = "USD";
    /** Supuesto para el mínimo de una tarjeta: la cuota que la pagaría en 36 meses. */
    static final int MESES_MINIMO_TARJETA = 36;
    /** Bola de nieve se recomienda si cuesta como máximo este % más de intereses que avalancha. */
    static final double TOLERANCIA_BOLA_DE_NIEVE = 0.01;

    private final DeudaRepositorio deudas;
    private final CuentaRepositorio cuentas;
    private final ServicioTrm servicioTrm;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public PlanDePago plan(BigDecimal pagoMensual, boolean incluirTarjetas) {
        Long usuarioId = usuarioActual.id();
        List<String> avisos = new ArrayList<>();
        List<SimuladorPlan.Item> items = new ArrayList<>();
        List<PlanDePago.DeudaDelPlan> entrada = new ArrayList<>();
        Trm[] trm = {null};
        boolean[] trmConsultada = {false};
        Supplier<Trm> trmPerezosa = () -> {
            if (!trmConsultada[0]) {
                trmConsultada[0] = true;
                trm[0] = servicioTrm.actual().orElse(null);
            }
            return trm[0];
        };

        for (Deuda d : deudas.todas(usuarioId)) {
            if (d.saldada()) {
                continue;
            }
            Double factor = factorAPesos(d.getMoneda(), trmPerezosa);
            if (factor == null) {
                avisos.add("«" + d.getNombre() + "» quedó por fuera: está en " + d.getMoneda()
                        + (USD.equals(d.getMoneda()) ? " y no hay TRM disponible." : " y el plan solo convierte dólares."));
                continue;
            }
            double tm = Amortizacion.tasaMensual(d.getTasaEa());
            double cargos = d.getCuota() == null ? 0 : d.cargos().doubleValue() * factor;
            double minimo = d.getCuota() == null ? 0 : d.getCuota().subtract(d.cargos()).doubleValue() * factor;
            double saldo = d.getSaldo().doubleValue() * factor;
            if (d.getCuota() == null) {
                avisos.add("«" + d.getNombre() + "» no tiene cuota fija: solo recibe dinero extra.");
            } else if (minimo <= saldo * tm) {
                avisos.add("La cuota de «" + d.getNombre() + "» no alcanza a cubrir los intereses del mes.");
            }
            items.add(new SimuladorPlan.Item("DEUDA", d.getId(), d.getNombre(), saldo, tm, minimo, cargos));
            entrada.add(new PlanDePago.DeudaDelPlan("DEUDA", d.getId(), d.getNombre(), Amortizacion.dinero(saldo),
                    d.getTasaEa(), Amortizacion.dinero(minimo + cargos), false));
        }

        if (incluirTarjetas) {
            boolean hayTarjetas = false;
            for (Cuenta c : cuentas.findAllByUsuarioIdAndTipoOrderByNombreAsc(usuarioId, TipoCuenta.TARJETA_CREDITO)) {
                if (!c.isActiva()) {
                    continue;
                }
                double saldo = 0;
                boolean fuera = false;
                if (c.getSaldo().signum() > 0) {
                    Double f = factorAPesos(c.getMoneda(), trmPerezosa);
                    if (f == null) fuera = true; else saldo += c.getSaldo().doubleValue() * f;
                }
                if (c.getDeudaUsd() != null && c.getDeudaUsd().signum() > 0) {
                    Double f = factorAPesos(USD, trmPerezosa);
                    if (f == null) fuera = true; else saldo += c.getDeudaUsd().doubleValue() * f;
                }
                if (fuera) {
                    avisos.add("Parte de la deuda de «" + c.getNombre() + "» está en dólares y no hay TRM: no se incluyó.");
                }
                if (saldo <= 0.005) {
                    continue;
                }
                hayTarjetas = true;
                double tm = Amortizacion.tasaMensual(c.getTasaEa());
                if (c.getTasaEa() == null) {
                    avisos.add("La tarjeta «" + c.getNombre() + "» no tiene tasa registrada: se tomó como 0 %. Agrégala en Cuentas.");
                }
                double minimo = Amortizacion.cuotaFija(saldo, tm, MESES_MINIMO_TARJETA);
                items.add(new SimuladorPlan.Item("TARJETA", c.getId(), c.getNombre(), saldo, tm, minimo, 0));
                entrada.add(new PlanDePago.DeudaDelPlan("TARJETA", c.getId(), c.getNombre(), Amortizacion.dinero(saldo),
                        c.getTasaEa() == null ? BigDecimal.ZERO.setScale(2) : c.getTasaEa(), Amortizacion.dinero(minimo), true));
            }
            if (hayTarjetas) {
                avisos.add("El pago mínimo de las tarjetas es un estimado (la cuota que las pagaría en "
                        + MESES_MINIMO_TARJETA + " meses); el real está en el extracto. Se supone que no se usan más.");
            }
        }

        double minimoTotal = items.stream().mapToDouble(i -> i.minimo + i.cargos).sum();
        BigDecimal minimoRedondeado = Amortizacion.dinero(minimoTotal);
        double pago = pagoMensual == null ? minimoTotal : pagoMensual.doubleValue();
        if (pagoMensual != null && pagoMensual.compareTo(minimoRedondeado) < 0) {
            throw new DatosInvalidosException(Map.of("pagoMensual",
                    "debe cubrir al menos los pagos mínimos (" + minimoRedondeado.toPlainString() + ")"));
        }
        if (items.isEmpty()) {
            return new PlanDePago(COP, Amortizacion.dinero(pago), minimoRedondeado, BigDecimal.ZERO.setScale(2),
                    trm[0] == null ? null : trm[0].valor(), null, List.of(), List.of(), avisos);
        }
        if (items.stream().allMatch(i -> i.minimo == 0) && pago <= 0) {
            throw new DatosInvalidosException(Map.of("pagoMensual", "indica cuánto puedes pagar al mes"));
        }

        YearMonth desde = YearMonth.now(reloj).plusMonths(1);
        PlanDePago.Resultado avalancha = SimuladorPlan.simular(items, pago, Estrategia.AVALANCHA, desde);
        PlanDePago.Resultado bola = SimuladorPlan.simular(items, pago, Estrategia.BOLA_DE_NIEVE, desde);
        PlanDePago.Resultado minimos = SimuladorPlan.simular(items, pago, Estrategia.SOLO_MINIMOS, desde);
        if (avalancha.meses() == null) {
            avisos.add("Con este pago mensual alguna deuda no se termina de pagar en 50 años: aumenta el pago.");
        }

        double saldoTotal = items.stream().mapToDouble(i -> i.saldo).sum();
        return new PlanDePago(COP, Amortizacion.dinero(pago), minimoRedondeado, Amortizacion.dinero(saldoTotal),
                trm[0] == null ? null : trm[0].valor().setScale(2, RoundingMode.HALF_UP),
                recomendar(avalancha, bola), entrada, List.of(avalancha, bola, minimos), avisos);
    }

    /**
     * Avalancha siempre paga menos o igual de intereses. Se recomienda bola de nieve solo si cuesta casi lo
     * mismo (hasta 1 % más de intereses) y elimina la primera deuda antes: la victoria temprana ayuda a
     * sostener el plan sin pagar de más.
     */
    static Estrategia recomendar(PlanDePago.Resultado avalancha, PlanDePago.Resultado bola) {
        if (avalancha.meses() == null || bola.meses() == null || avalancha.orden().isEmpty()) {
            return Estrategia.AVALANCHA;
        }
        double ia = avalancha.totalIntereses().doubleValue();
        double diferencia = bola.totalIntereses().doubleValue() - ia;
        Integer primeraBola = bola.orden().getFirst().mes();
        Integer primeraAvalancha = avalancha.orden().getFirst().mes();
        boolean ganaAntes = primeraBola != null && primeraAvalancha != null && primeraBola < primeraAvalancha;
        return ganaAntes && diferencia <= ia * TOLERANCIA_BOLA_DE_NIEVE ? Estrategia.BOLA_DE_NIEVE : Estrategia.AVALANCHA;
    }

    /** 1 para pesos, la TRM para dólares, null si no se puede convertir. */
    private static Double factorAPesos(String moneda, Supplier<Trm> trm) {
        if (COP.equals(moneda)) {
            return 1.0;
        }
        if (USD.equals(moneda)) {
            Trm t = trm.get();
            return t == null ? null : t.valor().doubleValue();
        }
        return null;
    }
}
