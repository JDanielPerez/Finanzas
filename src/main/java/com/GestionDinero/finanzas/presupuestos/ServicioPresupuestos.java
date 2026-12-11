package com.GestionDinero.finanzas.presupuestos;

import com.GestionDinero.finanzas.categorias.Categoria;
import com.GestionDinero.finanzas.categorias.CategoriaRepositorio;
import com.GestionDinero.finanzas.categorias.TipoCategoria;
import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
import com.GestionDinero.finanzas.comun.web.ConflictoException;
import com.GestionDinero.finanzas.comun.web.DatosInvalidosException;
import com.GestionDinero.finanzas.comun.web.RecursoNoEncontradoException;
import com.GestionDinero.finanzas.gastos.Gasto;
import com.GestionDinero.finanzas.gastos.GastoRepositorio;
import com.GestionDinero.finanzas.tasacambio.ServicioTrm;
import com.GestionDinero.finanzas.tasacambio.Trm;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Presupuestos mensuales y su seguimiento contra los gastos del mes.
 *
 * <p>Solo cuentan los gastos (módulo {@code gastos}); las transferencias no son gastos y no se leen aquí.
 * Los gastos en otra moneda se convierten entre COP y USD con la TRM del día (un valor aproximado
 * en meses pasados); en otros pares de monedas no se convierten.</p>
 */
@Service
@RequiredArgsConstructor
public class ServicioPresupuestos {

    public static final String COP = "COP";
    public static final String USD = "USD";

    /** Desde este porcentaje usado el presupuesto queda en estado CERCA. */
    static final BigDecimal UMBRAL_CERCA = BigDecimal.valueOf(80);

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final PresupuestoRepositorio repositorio;
    private final CategoriaRepositorio categorias;
    private final GastoRepositorio gastos;
    private final ServicioTrm servicioTrm;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public SeguimientoPresupuestos seguimiento(YearMonth mes) {
        Long usuarioId = usuarioActual.id();
        YearMonth m = mes == null ? YearMonth.now(reloj) : mes;
        List<Presupuesto> presupuestos = repositorio.delMes(usuarioId, m.atDay(1));
        List<Gasto> delMes = gastosDelMes(usuarioId, m);

        Map<Long, List<Gasto>> porCategoria = new LinkedHashMap<>();
        for (Gasto g : delMes) {
            porCategoria.computeIfAbsent(g.getCategoria().getId(), c -> new ArrayList<>()).add(g);
        }
        Conversor conversor = new Conversor(() -> servicioTrm.actual().map(Trm::valor).orElse(null));

        List<PresupuestoRespuesta> respuestas = presupuestos.stream()
                .map(p -> respuesta(p, porCategoria.getOrDefault(p.getCategoria().getId(), List.of()), conversor))
                .toList();

        Set<Long> conPresupuesto = new HashSet<>();
        presupuestos.forEach(p -> conPresupuesto.add(p.getCategoria().getId()));

        return new SeguimientoPresupuestos(m, avanceMes(m), conversor.trmUsada(), respuestas,
                totales(respuestas), sinPresupuesto(porCategoria, conPresupuesto));
    }

    @Transactional(readOnly = true)
    public PresupuestoRespuesta obtener(Long id) {
        return respuestaCon(buscarPropio(id));
    }

    @Transactional
    public PresupuestoRespuesta crear(SolicitudPresupuesto s) {
        Long usuarioId = usuarioActual.id();
        Categoria categoria = categoriaPropia(usuarioId, s.categoriaId());
        validar(categoria, null);
        validarLibre(usuarioId, categoria.getId(), s.mes());

        Presupuesto p = new Presupuesto();
        p.setUsuarioId(usuarioId);
        aplicar(p, s, categoria);
        return respuestaCon(repositorio.save(p));
    }

    @Transactional
    public PresupuestoRespuesta actualizar(Long id, SolicitudPresupuesto s) {
        Presupuesto p = buscarPropio(id);
        Categoria categoria = categoriaPropia(p.getUsuarioId(), s.categoriaId());
        validar(categoria, p);
        boolean cambiaClave = !Objects.equals(p.getCategoria().getId(), categoria.getId()) || !p.getMesAnio().equals(s.mes());
        if (cambiaClave) {
            validarLibre(p.getUsuarioId(), categoria.getId(), s.mes());
        }
        aplicar(p, s, categoria);
        return respuestaCon(p);
    }

    @Transactional
    public void eliminar(Long id) {
        repositorio.delete(buscarPropio(id));
    }

    /**
     * Crea en {@code hacia} los presupuestos de {@code desde} (mismo monto y moneda), salvo los de
     * categorías que ya tienen presupuesto en {@code hacia} o que están inactivas.
     */
    @Transactional
    public ResultadoCopia copiar(SolicitudCopia s) {
        if (s.desde().equals(s.hacia())) {
            throw new DatosInvalidosException(Map.of("hacia", "debe ser un mes distinto al de origen"));
        }
        Long usuarioId = usuarioActual.id();
        List<Presupuesto> origen = repositorio.delMes(usuarioId, s.desde().atDay(1));
        Set<Long> yaTienen = new HashSet<>();
        repositorio.delMes(usuarioId, s.hacia().atDay(1)).forEach(p -> yaTienen.add(p.getCategoria().getId()));

        int copiados = 0;
        for (Presupuesto o : origen) {
            if (!o.getCategoria().isActiva() || yaTienen.contains(o.getCategoria().getId())) {
                continue;
            }
            Presupuesto p = new Presupuesto();
            p.setUsuarioId(usuarioId);
            p.setCategoria(o.getCategoria());
            p.setMesAnio(s.hacia());
            p.setMonto(o.getMonto());
            p.setMoneda(o.getMoneda());
            repositorio.save(p);
            copiados++;
        }
        return new ResultadoCopia(copiados, origen.size() - copiados);
    }

    /** Respuesta de un solo presupuesto: lee los gastos de su categoría en su mes. */
    private PresupuestoRespuesta respuestaCon(Presupuesto p) {
        YearMonth m = p.getMesAnio();
        List<Gasto> deLaCategoria = gastos.buscar(p.getUsuarioId(), m.atDay(1), m.atEndOfMonth(), p.getCategoria().getId(), null);
        return respuesta(p, deLaCategoria, new Conversor(() -> servicioTrm.actual().map(Trm::valor).orElse(null)));
    }

    private static PresupuestoRespuesta respuesta(Presupuesto p, List<Gasto> deLaCategoria, Conversor conversor) {
        BigDecimal gastado = BigDecimal.ZERO;
        boolean convertido = false;
        long sinConvertir = 0;
        for (Gasto g : deLaCategoria) {
            BigDecimal valor = conversor.convertir(g.getMonto(), g.getMoneda(), p.getMoneda());
            if (valor == null) {
                sinConvertir++;
                continue;
            }
            convertido |= !g.getMoneda().equals(p.getMoneda());
            gastado = gastado.add(valor);
        }
        BigDecimal porcentaje = porcentaje(gastado, p.getMonto());
        return new PresupuestoRespuesta(p.getId(), p.getCategoria().getId(), p.getCategoria().getNombre(),
                p.getCategoria().isActiva(), p.getMesAnio(), p.getMonto(), p.getMoneda(),
                gastado, p.getMonto().subtract(gastado), porcentaje, estado(gastado, p.getMonto(), porcentaje),
                deLaCategoria.size() - sinConvertir, convertido, sinConvertir);
    }

    static EstadoPresupuesto estado(BigDecimal gastado, BigDecimal monto, BigDecimal porcentaje) {
        if (gastado.compareTo(monto) > 0) {
            return EstadoPresupuesto.EXCEDIDO;
        }
        return porcentaje.compareTo(UMBRAL_CERCA) >= 0 ? EstadoPresupuesto.CERCA : EstadoPresupuesto.BIEN;
    }

    private static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        if (total.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return parte.multiply(CIEN).divide(total, 1, RoundingMode.HALF_UP);
    }

    /** % del mes transcurrido hoy: 100 si ya pasó, 0 si es futuro. */
    private BigDecimal avanceMes(YearMonth m) {
        LocalDate hoy = LocalDate.now(reloj);
        YearMonth actual = YearMonth.from(hoy);
        if (m.isBefore(actual)) {
            return CIEN;
        }
        if (m.isAfter(actual)) {
            return BigDecimal.ZERO;
        }
        return porcentaje(BigDecimal.valueOf(hoy.getDayOfMonth()), BigDecimal.valueOf(m.lengthOfMonth()));
    }

    private static List<SeguimientoPresupuestos.Total> totales(List<PresupuestoRespuesta> respuestas) {
        Map<String, BigDecimal[]> porMoneda = new TreeMap<>();
        for (PresupuestoRespuesta r : respuestas) {
            BigDecimal[] t = porMoneda.computeIfAbsent(r.moneda(), m -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            t[0] = t[0].add(r.monto());
            t[1] = t[1].add(r.gastado());
        }
        List<SeguimientoPresupuestos.Total> resultado = new ArrayList<>();
        porMoneda.forEach((moneda, t) -> resultado.add(
                new SeguimientoPresupuestos.Total(moneda, t[0], t[1], t[0].subtract(t[1]), porcentaje(t[1], t[0]))));
        return resultado;
    }

    /** Gastos de categorías sin presupuesto, por categoría y moneda del gasto, de mayor a menor. */
    private static List<SeguimientoPresupuestos.SinPresupuesto> sinPresupuesto(Map<Long, List<Gasto>> porCategoria,
                                                                              Set<Long> conPresupuesto) {
        List<SeguimientoPresupuestos.SinPresupuesto> resultado = new ArrayList<>();
        porCategoria.forEach((categoriaId, lista) -> {
            if (conPresupuesto.contains(categoriaId)) {
                return;
            }
            Map<String, List<Gasto>> porMoneda = new TreeMap<>();
            lista.forEach(g -> porMoneda.computeIfAbsent(g.getMoneda(), m -> new ArrayList<>()).add(g));
            porMoneda.forEach((moneda, gs) -> resultado.add(new SeguimientoPresupuestos.SinPresupuesto(
                    categoriaId, gs.getFirst().getCategoria().getNombre(), moneda,
                    gs.stream().map(Gasto::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add), gs.size())));
        });
        resultado.sort(Comparator.comparing(SeguimientoPresupuestos.SinPresupuesto::moneda)
                .thenComparing(SeguimientoPresupuestos.SinPresupuesto::gastado, Comparator.reverseOrder()));
        return resultado;
    }

    private List<Gasto> gastosDelMes(Long usuarioId, YearMonth m) {
        return gastos.buscar(usuarioId, m.atDay(1), m.atEndOfMonth(), null, null);
    }

    private static void aplicar(Presupuesto p, SolicitudPresupuesto s, Categoria categoria) {
        p.setCategoria(categoria);
        p.setMesAnio(s.mes());
        p.setMonto(s.monto());
        p.setMoneda(s.moneda() == null ? COP : s.moneda());
    }

    /**
     * La categoría debe ser de gastos. Al editar ({@code actual} no null) se puede conservar una categoría
     * que se desactivó después, pero no elegir una inactiva nueva.
     */
    private static void validar(Categoria categoria, Presupuesto actual) {
        if (categoria.getTipo() != TipoCategoria.GASTO) {
            throw new DatosInvalidosException(Map.of("categoriaId", "debe ser una categoría de gastos"));
        }
        boolean esLaMisma = actual != null && Objects.equals(actual.getCategoria().getId(), categoria.getId());
        if (!categoria.isActiva() && !esLaMisma) {
            throw new DatosInvalidosException(Map.of("categoriaId", "la categoría está inactiva"));
        }
    }

    private void validarLibre(Long usuarioId, Long categoriaId, YearMonth mes) {
        if (repositorio.existsByUsuarioIdAndCategoriaIdAndMes(usuarioId, categoriaId, mes.atDay(1))) {
            throw new ConflictoException("Ya tienes un presupuesto para esa categoría en ese mes");
        }
    }

    private Presupuesto buscarPropio(Long id) {
        return repositorio.buscarPropio(id, usuarioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Presupuesto no encontrado"));
    }

    /** Una categoría ajena o inexistente se reporta como campo inválido (sin revelar que existe). */
    private Categoria categoriaPropia(Long usuarioId, Long id) {
        return categorias.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new DatosInvalidosException(Map.of("categoriaId", "categoría no encontrada")));
    }

    /**
     * Convierte montos entre COP y USD con la TRM, que se consulta solo la primera vez que hace falta.
     * Devuelve null si no se puede convertir (no hay TRM u otro par de monedas).
     */
    static final class Conversor {

        private final Supplier<BigDecimal> fuente;
        private boolean consultada;
        private BigDecimal trm;

        Conversor(Supplier<BigDecimal> fuente) {
            this.fuente = fuente;
        }

        BigDecimal convertir(BigDecimal monto, String de, String a) {
            if (de.equals(a)) {
                return monto;
            }
            boolean parCopUsd = (COP.equals(de) && USD.equals(a)) || (USD.equals(de) && COP.equals(a));
            if (!parCopUsd || trm() == null) {
                return null;
            }
            return USD.equals(de)
                    ? monto.multiply(trm).setScale(2, RoundingMode.HALF_UP)
                    : monto.divide(trm, 2, RoundingMode.HALF_UP);
        }

        /** La TRM si se usó para convertir algo; null si no hizo falta o no hay. */
        BigDecimal trmUsada() {
            return consultada ? trm : null;
        }

        private BigDecimal trm() {
            if (!consultada) {
                consultada = true;
                trm = fuente.get();
            }
            return trm;
        }
    }
}
