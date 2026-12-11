package com.GestionDinero.finanzas.gastos;

import com.GestionDinero.finanzas.categorias.Categoria;
import com.GestionDinero.finanzas.categorias.CategoriaRepositorio;
import com.GestionDinero.finanzas.categorias.TipoCategoria;
import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
import com.GestionDinero.finanzas.comun.web.ConflictoException;
import com.GestionDinero.finanzas.comun.web.DatosInvalidosException;
import com.GestionDinero.finanzas.comun.web.RecursoNoEncontradoException;
import com.GestionDinero.finanzas.cuentas.Cuenta;
import com.GestionDinero.finanzas.cuentas.CuentaRepositorio;
import com.GestionDinero.finanzas.cuentas.TipoCuenta;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Gastos y su efecto en las cuentas.
 *
 * <ul>
 *   <li>Crear con afectaSaldo: ahorros/fiducuenta → saldo −= monto; tarjeta de crédito → deuda += monto
 *       en la moneda del gasto (COP en {@code saldo}, USD en {@code deudaUsd} si la tarjeta es en pesos).</li>
 *   <li>Editar: se revierte el efecto anterior (en la cuenta y moneda anteriores) y se aplica el nuevo.</li>
 *   <li>Eliminar con afectaSaldo: se revierte el efecto.</li>
 * </ul>
 * No se bloquea un saldo negativo ni pasar el cupo: el registro refleja lo que ya pasó.
 */
@Service
@RequiredArgsConstructor
public class ServicioGastos {

    /**
     * Cuentas con las que se puede pagar un gasto. CDT no (el dinero está inmovilizado) y broker
     * tampoco (para gastar primero se pasa la plata a una cuenta).
     */
    public static final Set<TipoCuenta> CUENTAS_ORIGEN = EnumSet.of(TipoCuenta.AHORROS, TipoCuenta.TARJETA_CREDITO, TipoCuenta.FIDUCUENTA);

    public static final String USD = "USD";

    private final GastoRepositorio repositorio;
    private final CategoriaRepositorio categorias;
    private final CuentaRepositorio cuentas;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public List<GastoRespuesta> listar(FiltroGastos filtro) {
        return buscar(filtro).stream().map(GastoRespuesta::de).toList();
    }

    @Transactional(readOnly = true)
    public List<TotalesGastos> totales(FiltroGastos filtro) {
        Map<String, Map<Long, List<Gasto>>> porMoneda = new TreeMap<>();
        for (Gasto g : buscar(filtro)) {
            porMoneda.computeIfAbsent(g.getMoneda(), m -> new LinkedHashMap<>())
                    .computeIfAbsent(g.getCategoria().getId(), c -> new ArrayList<>())
                    .add(g);
        }
        List<TotalesGastos> resultado = new ArrayList<>();
        porMoneda.forEach((moneda, grupos) -> {
            List<TotalesGastos.PorCategoria> detalle = grupos.values().stream()
                    .map(lista -> new TotalesGastos.PorCategoria(
                            lista.getFirst().getCategoria().getId(),
                            lista.getFirst().getCategoria().getNombre(),
                            suma(lista), lista.size()))
                    .sorted(Comparator.comparing(TotalesGastos.PorCategoria::total).reversed())
                    .toList();
            BigDecimal total = detalle.stream().map(TotalesGastos.PorCategoria::total).reduce(BigDecimal.ZERO, BigDecimal::add);
            long cantidad = detalle.stream().mapToLong(TotalesGastos.PorCategoria::cantidad).sum();
            resultado.add(new TotalesGastos(moneda, total, cantidad, detalle));
        });
        return resultado;
    }

    @Transactional(readOnly = true)
    public GastoRespuesta obtener(Long id) {
        return GastoRespuesta.de(buscarPropio(id));
    }

    @Transactional
    public GastoRespuesta crear(SolicitudGasto s) {
        return crear(s, null, null);
    }

    /**
     * Crea el gasto de un pago de un gasto programado (mismas reglas que un gasto normal) y lo deja
     * enlazado a él. Lo usa {@code gastosprogramados}, que ya verificó que el programado es del usuario.
     */
    @Transactional
    public GastoRespuesta crearPagoProgramado(SolicitudGasto s, Long gastoProgramadoId) {
        return crear(s, Objects.requireNonNull(gastoProgramadoId), null);
    }

    /**
     * Crea el gasto del pago de una deuda (mismas reglas que un gasto normal: resta del saldo o suma a la
     * deuda de la tarjeta). Lo usa {@code deudas}, que ya verificó que la deuda es del usuario. Ese gasto
     * no se puede editar ni eliminar desde Gastos, solo deshaciendo el pago en Deudas.
     */
    @Transactional
    public GastoRespuesta crearPagoDeuda(SolicitudGasto s, Long deudaId) {
        return crear(s, null, Objects.requireNonNull(deudaId));
    }

    /** Elimina el gasto de un pago de deuda y revierte su efecto en la cuenta (lo llama {@code deudas}). */
    @Transactional
    public void eliminarPagoDeuda(Long gastoId) {
        repositorio.findByIdAndUsuarioId(gastoId, usuarioActual.id()).ifPresent(gasto -> {
            efectoEnCuenta(gasto, -1);
            repositorio.delete(gasto);
        });
    }

    /** Historial de pagos de un gasto programado del usuario actual. */
    @Transactional(readOnly = true)
    public List<GastoRespuesta> pagosDeProgramado(Long gastoProgramadoId) {
        return repositorio.pagosDeProgramado(usuarioActual.id(), gastoProgramadoId).stream()
                .map(GastoRespuesta::de).toList();
    }

    private GastoRespuesta crear(SolicitudGasto s, Long gastoProgramadoId, Long deudaId) {
        Long usuarioId = usuarioActual.id();
        Categoria categoria = categoriaPropia(usuarioId, s.categoriaId());
        Cuenta cuenta = cuentaPropia(usuarioId, s.cuentaId());
        String moneda = validar(s, categoria, cuenta, null);

        Gasto gasto = new Gasto();
        gasto.setUsuarioId(usuarioId);
        gasto.setGastoProgramadoId(gastoProgramadoId);
        gasto.setDeudaId(deudaId);
        aplicar(gasto, s, moneda, categoria, cuenta);
        efectoEnCuenta(gasto, +1);
        return GastoRespuesta.de(repositorio.save(gasto));
    }

    @Transactional
    public GastoRespuesta actualizar(Long id, SolicitudGasto s) {
        Gasto gasto = buscarPropio(id);
        noEsPagoDeDeuda(gasto);
        Long usuarioId = gasto.getUsuarioId();
        Categoria categoria = categoriaPropia(usuarioId, s.categoriaId());
        Cuenta cuenta = cuentaPropia(usuarioId, s.cuentaId());
        String moneda = validar(s, categoria, cuenta, gasto);

        efectoEnCuenta(gasto, -1);
        aplicar(gasto, s, moneda, categoria, cuenta);
        efectoEnCuenta(gasto, +1);
        return GastoRespuesta.de(gasto);
    }

    @Transactional
    public void eliminar(Long id) {
        Gasto gasto = buscarPropio(id);
        noEsPagoDeDeuda(gasto);
        efectoEnCuenta(gasto, -1);
        repositorio.delete(gasto);
    }

    private List<Gasto> buscar(FiltroGastos f) {
        LocalDate desde = f.mes() == null ? null : f.mes().atDay(1);
        LocalDate hasta = f.mes() == null ? null : f.mes().atEndOfMonth();
        return repositorio.buscar(usuarioActual.id(), desde, hasta, f.categoriaId(), f.cuentaId());
    }

    private static void aplicar(Gasto g, SolicitudGasto s, String moneda, Categoria categoria, Cuenta cuenta) {
        g.setFecha(s.fecha());
        g.setMonto(s.monto());
        g.setMoneda(moneda);
        g.setDescripcion(s.descripcion() == null || s.descripcion().isBlank() ? null : s.descripcion().trim());
        g.setCategoria(categoria);
        g.setCuenta(cuenta);
        g.setAfectaSaldo(s.afectaSaldo() == null || s.afectaSaldo());
    }

    /**
     * Aplica (signo +1) o revierte (−1) el gasto en su cuenta, si afecta el saldo.
     * Ahorros/fiducuenta: el saldo baja. Tarjeta: la deuda sube en la moneda del gasto.
     */
    private static void efectoEnCuenta(Gasto g, int signo) {
        if (!g.isAfectaSaldo()) {
            return;
        }
        Cuenta c = g.getCuenta();
        BigDecimal monto = signo > 0 ? g.getMonto() : g.getMonto().negate();
        if (c.getTipo() != TipoCuenta.TARJETA_CREDITO) {
            c.setSaldo(c.getSaldo().subtract(monto));
        } else if (g.getMoneda().equals(c.getMoneda())) {
            c.setSaldo(c.getSaldo().add(monto));
        } else {
            BigDecimal deuda = (c.getDeudaUsd() == null ? BigDecimal.ZERO : c.getDeudaUsd()).add(monto);
            c.setDeudaUsd(deuda.signum() == 0 ? null : deuda);
        }
    }

    /** Monedas permitidas: la de la cuenta; en una tarjeta de crédito que no es en dólares, también USD. */
    public static boolean monedaPermitida(Cuenta cuenta, String moneda) {
        return moneda.equals(cuenta.getMoneda())
                || (cuenta.getTipo() == TipoCuenta.TARJETA_CREDITO && USD.equals(moneda));
    }

    /**
     * Reglas de negocio; devuelve la moneda del gasto. Al editar ({@code actual} no null) se permite
     * conservar una categoría o cuenta que se haya desactivado después, pero no elegir una inactiva nueva.
     */
    private String validar(SolicitudGasto s, Categoria categoria, Cuenta cuenta, Gasto actual) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (categoria.getTipo() != TipoCategoria.GASTO) {
            errores.put("categoriaId", "debe ser una categoría de gastos");
        } else if (!categoria.isActiva() && (actual == null || !Objects.equals(actual.getCategoria().getId(), categoria.getId()))) {
            errores.put("categoriaId", "la categoría está inactiva");
        }
        String moneda = s.moneda() == null ? cuenta.getMoneda() : s.moneda();
        if (!CUENTAS_ORIGEN.contains(cuenta.getTipo())) {
            errores.put("cuentaId", "un gasto solo se puede pagar con ahorros, tarjeta de crédito o fiducuenta");
        } else if (!cuenta.isActiva() && (actual == null || !Objects.equals(actual.getCuenta().getId(), cuenta.getId()))) {
            errores.put("cuentaId", "la cuenta está inactiva");
        } else if (!monedaPermitida(cuenta, moneda)) {
            boolean tarjetaEnPesos = cuenta.getTipo() == TipoCuenta.TARJETA_CREDITO && !USD.equals(cuenta.getMoneda());
            errores.put("moneda", tarjetaEnPesos
                    ? "la tarjeta acepta gastos en " + cuenta.getMoneda() + " o USD"
                    : "debe ser la moneda de la cuenta (" + cuenta.getMoneda() + ")");
        }
        if (s.fecha().isAfter(LocalDate.now(reloj))) {
            errores.put("fecha", "no puede ser una fecha futura");
        }
        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
        return moneda;
    }

    /** Un pago de deuda también bajó el saldo de la deuda: cambiarlo aquí dejaría las dos cosas descuadradas. */
    private static void noEsPagoDeDeuda(Gasto gasto) {
        if (gasto.getDeudaId() != null) {
            throw new ConflictoException("Este gasto es el pago de una deuda. Para corregirlo, deshaz el pago desde Deudas.");
        }
    }

    private Gasto buscarPropio(Long id) {
        return repositorio.findByIdAndUsuarioId(id, usuarioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Gasto no encontrado"));
    }

    /** Una categoría ajena o inexistente se reporta como campo inválido (sin revelar que existe). */
    private Categoria categoriaPropia(Long usuarioId, Long id) {
        return categorias.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new DatosInvalidosException(Map.of("categoriaId", "categoría no encontrada")));
    }

    private Cuenta cuentaPropia(Long usuarioId, Long id) {
        return cuentas.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new DatosInvalidosException(Map.of("cuentaId", "cuenta no encontrada")));
    }

    private static BigDecimal suma(List<Gasto> lista) {
        return lista.stream().map(Gasto::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
