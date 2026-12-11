package com.GestionDinero.finanzas.deudas;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Simula mes a mes el pago de varias deudas con un pago mensual fijo.
 *
 * <p>Cada mes: se cargan los intereses (tasa mensual equivalente a la E.A.), se pagan los cargos y el
 * mínimo de cada deuda, y lo que sobra del pago mensual (el "extra", que crece cuando se termina una
 * deuda porque su cuota queda libre) va a la deuda que indique la estrategia; si la salda, lo que queda
 * pasa a la siguiente.</p>
 */
final class SimuladorPlan {

    /** Deuda en simulación (valores en pesos). */
    static final class Item {
        final String origen;
        final Long id;
        final String nombre;
        final double tasaMensual;
        final double minimo;   // parte de capital + intereses del pago mínimo
        final double cargos;   // seguros: se pagan mientras haya saldo, no bajan el capital
        double saldo;
        double intereses;
        Integer mesSaldada;

        Item(String origen, Long id, String nombre, double saldo, double tasaMensual, double minimo, double cargos) {
            this.origen = origen;
            this.id = id;
            this.nombre = nombre;
            this.saldo = saldo;
            this.tasaMensual = tasaMensual;
            this.minimo = minimo;
            this.cargos = cargos;
        }

        Item copia() {
            return new Item(origen, id, nombre, saldo, tasaMensual, minimo, cargos);
        }

        boolean activa() {
            return saldo > 0.005;
        }
    }

    private SimuladorPlan() {
    }

    static Comparator<Item> orden(Estrategia e) {
        Comparator<Item> porTasa = Comparator.comparingDouble((Item i) -> -i.tasaMensual);
        Comparator<Item> porSaldo = Comparator.comparingDouble((Item i) -> i.saldo);
        return e == Estrategia.BOLA_DE_NIEVE
                ? porSaldo.thenComparing(porTasa)
                : porTasa.thenComparing(porSaldo);
    }

    static PlanDePago.Resultado simular(List<Item> originales, double pagoMensual, Estrategia estrategia, YearMonth desde) {
        List<Item> items = originales.stream().map(Item::copia).toList();
        List<PlanDePago.Mes> cronograma = new ArrayList<>();
        double totalIntereses = 0;
        double totalPagado = 0;
        int mes = 0;
        while (items.stream().anyMatch(Item::activa) && mes < Amortizacion.MAX_MESES) {
            mes++;
            List<Item> activas = items.stream().filter(Item::activa).toList();
            double interesesMes = 0;
            for (Item i : activas) {
                double interes = i.saldo * i.tasaMensual;
                i.saldo += interes;
                i.intereses += interes;
                interesesMes += interes;
            }
            double disponible = estrategia == Estrategia.SOLO_MINIMOS
                    ? activas.stream().mapToDouble(i -> i.minimo + i.cargos).sum()
                    : pagoMensual;
            double pagadoMes = 0;
            for (Item i : activas) {
                double pago = i.cargos + Math.min(i.minimo, i.saldo);
                i.saldo -= pago - i.cargos;
                disponible -= pago;
                pagadoMes += pago;
            }
            String enfoque = null;
            if (estrategia != Estrategia.SOLO_MINIMOS && disponible > 0.005) {
                List<Item> objetivo = activas.stream().filter(Item::activa).sorted(orden(estrategia)).toList();
                for (Item i : objetivo) {
                    if (disponible <= 0.005) {
                        break;
                    }
                    if (enfoque == null) {
                        enfoque = i.nombre;
                    }
                    double pago = Math.min(disponible, i.saldo);
                    i.saldo -= pago;
                    disponible -= pago;
                    pagadoMes += pago;
                }
            }
            List<String> saldadas = new ArrayList<>();
            for (Item i : activas) {
                if (!i.activa()) {
                    i.saldo = 0;
                    i.mesSaldada = mes;
                    saldadas.add(i.nombre);
                }
            }
            totalIntereses += interesesMes;
            totalPagado += pagadoMes;
            double saldoTotal = items.stream().mapToDouble(i -> i.saldo).sum();
            cronograma.add(new PlanDePago.Mes(mes, desde.plusMonths(mes - 1L), Amortizacion.dinero(pagadoMes),
                    Amortizacion.dinero(interesesMes), Amortizacion.dinero(saldoTotal), enfoque, saldadas));
        }

        boolean termina = items.stream().noneMatch(Item::activa);
        List<PlanDePago.Saldada> orden = items.stream()
                .sorted(Comparator.comparing((Item i) -> i.mesSaldada, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(i -> new PlanDePago.Saldada(i.origen, i.id, i.nombre, i.mesSaldada,
                        i.mesSaldada == null ? null : desde.plusMonths(i.mesSaldada - 1L), Amortizacion.dinero(i.intereses)))
                .toList();
        return new PlanDePago.Resultado(estrategia, termina ? mes : null,
                termina && mes > 0 ? desde.plusMonths(mes - 1L) : null,
                Amortizacion.dinero(totalIntereses), Amortizacion.dinero(totalPagado), orden, cronograma);
    }
}
