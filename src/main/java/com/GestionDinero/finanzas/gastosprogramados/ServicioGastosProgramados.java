package com.GestionDinero.finanzas.gastosprogramados;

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
import com.GestionDinero.finanzas.gastos.GastoRespuesta;
import com.GestionDinero.finanzas.gastos.ServicioGastos;
import com.GestionDinero.finanzas.gastos.SolicitudGasto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Gastos programados: CRUD, registrar el pago de un periodo (crea un gasto real con
 * {@link ServicioGastos}) u omitirlo, y la lista de próximos pagos para el resumen.
 */
@Service
@RequiredArgsConstructor
public class ServicioGastosProgramados {

    /** Orden del listado: primero lo que hay que pagar (por fecha), luego terminados e inactivos. */
    private static final Comparator<GastoProgramado> ORDEN = Comparator
            .comparing((GastoProgramado g) -> !g.isActivo())
            .thenComparing(GastoProgramado::getProximaFecha, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(GastoProgramado::getNombre, String.CASE_INSENSITIVE_ORDER);

    private final GastoProgramadoRepositorio repositorio;
    private final CategoriaRepositorio categorias;
    private final CuentaRepositorio cuentas;
    private final ServicioGastos servicioGastos;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public List<GastoProgramadoRespuesta> listar() {
        LocalDate hoy = hoy();
        return repositorio.todos(usuarioActual.id()).stream()
                .sorted(ORDEN)
                .map(g -> GastoProgramadoRespuesta.de(g, hoy))
                .toList();
    }

    /** Pagos pendientes de los activos hasta dentro de {@code dias} días, incluidos los vencidos. */
    @Transactional(readOnly = true)
    public List<GastoProgramadoRespuesta> proximos(int dias) {
        if (dias < 0 || dias > 366) {
            throw new DatosInvalidosException(Map.of("dias", "debe estar entre 0 y 366"));
        }
        LocalDate hoy = hoy();
        return repositorio.pendientesHasta(usuarioActual.id(), hoy.plusDays(dias)).stream()
                .map(g -> GastoProgramadoRespuesta.de(g, hoy))
                .toList();
    }

    @Transactional(readOnly = true)
    public GastoProgramadoRespuesta obtener(Long id) {
        return GastoProgramadoRespuesta.de(buscarPropio(id), hoy());
    }

    @Transactional(readOnly = true)
    public List<GastoRespuesta> pagos(Long id) {
        buscarPropio(id);
        return servicioGastos.pagosDeProgramado(id);
    }

    @Transactional
    public GastoProgramadoRespuesta crear(SolicitudGastoProgramado s) {
        Long usuarioId = usuarioActual.id();
        Categoria categoria = categoriaPropia(usuarioId, s.categoriaId());
        Cuenta cuenta = cuentaPropia(usuarioId, s.cuentaId());
        String moneda = validar(s, categoria, cuenta, null);

        GastoProgramado g = new GastoProgramado();
        g.setUsuarioId(usuarioId);
        aplicar(g, s, moneda, categoria, cuenta);
        return GastoProgramadoRespuesta.de(repositorio.save(g), hoy());
    }

    @Transactional
    public GastoProgramadoRespuesta actualizar(Long id, SolicitudGastoProgramado s) {
        GastoProgramado g = buscarPropio(id);
        Categoria categoria = categoriaPropia(g.getUsuarioId(), s.categoriaId());
        Cuenta cuenta = cuentaPropia(g.getUsuarioId(), s.cuentaId());
        String moneda = validar(s, categoria, cuenta, g);
        aplicar(g, s, moneda, categoria, cuenta);
        return GastoProgramadoRespuesta.de(g, hoy());
    }

    /** Los gastos ya registrados como pagos se conservan (quedan como gastos sin programado). */
    @Transactional
    public void eliminar(Long id) {
        repositorio.delete(buscarPropio(id));
    }

    /**
     * Registra el pago del periodo actual: crea el gasto (resta del saldo o suma a la deuda, según la
     * cuenta y {@code afectaSaldo}) y avanza la próxima fecha un periodo. La próxima fecha avanza desde
     * la fecha programada, no desde la del pago: pagar tarde o adelantado no corre el calendario.
     */
    @Transactional
    public RespuestaPago registrarPago(Long id, SolicitudPago s) {
        GastoProgramado g = conPagoPendiente(id);
        String moneda = s.moneda() != null ? s.moneda() : s.cuentaId() == null ? g.getMoneda() : null;
        String descripcion = s.descripcion() == null || s.descripcion().isBlank() ? g.getNombre() : s.descripcion();
        SolicitudGasto gasto = new SolicitudGasto(
                s.fecha(),
                s.monto() != null ? s.monto() : g.getMonto(),
                moneda,
                descripcion,
                g.getCategoria().getId(),
                s.cuentaId() != null ? s.cuentaId() : g.getCuenta().getId(),
                s.afectaSaldo());
        GastoRespuesta creado = servicioGastos.crearPagoProgramado(gasto, g.getId());
        g.avanzar();
        return new RespuestaPago(creado, GastoProgramadoRespuesta.de(g, hoy()));
    }

    /** Salta el periodo actual sin crear gasto (p. ej. un mes que no se cobró). */
    @Transactional
    public GastoProgramadoRespuesta omitir(Long id) {
        GastoProgramado g = conPagoPendiente(id);
        g.avanzar();
        return GastoProgramadoRespuesta.de(g, hoy());
    }

    private GastoProgramado conPagoPendiente(Long id) {
        GastoProgramado g = buscarPropio(id);
        if (!g.isActivo()) {
            throw new ConflictoException("El gasto programado está inactivo. Actívalo para registrar pagos.");
        }
        if (g.getProximaFecha() == null) {
            throw new ConflictoException("El gasto programado ya no tiene pagos pendientes.");
        }
        return g;
    }

    private static void aplicar(GastoProgramado g, SolicitudGastoProgramado s, String moneda, Categoria categoria, Cuenta cuenta) {
        g.setNombre(s.nombre().trim());
        g.setMonto(s.monto());
        g.setMoneda(moneda);
        g.setMontoEstimado(Boolean.TRUE.equals(s.montoEstimado()));
        g.setCategoria(categoria);
        g.setCuenta(cuenta);
        g.setFrecuencia(s.frecuencia());
        // El día de referencia solo cambia cuando el usuario cambia la próxima fecha: así un pago
        // del 31 que hoy está en el 28 de febrero conserva el 31 al editar otro campo.
        if (s.proximaFecha() != null && !s.proximaFecha().equals(g.getProximaFecha())) {
            g.setDiaPago(s.proximaFecha().getDayOfMonth());
        }
        g.setProximaFecha(s.proximaFecha());
        g.setFechaFin(s.fechaFin());
        g.setActivo(s.activo() == null || s.activo());
    }

    /**
     * Reglas de negocio (las mismas de un gasto para categoría, cuenta y moneda); devuelve la moneda.
     * Al editar se permite conservar una categoría o cuenta que se desactivó después.
     */
    private String validar(SolicitudGastoProgramado s, Categoria categoria, Cuenta cuenta, GastoProgramado actual) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (categoria.getTipo() != TipoCategoria.GASTO) {
            errores.put("categoriaId", "debe ser una categoría de gastos");
        } else if (!categoria.isActiva() && (actual == null || !Objects.equals(actual.getCategoria().getId(), categoria.getId()))) {
            errores.put("categoriaId", "la categoría está inactiva");
        }
        String moneda = s.moneda() == null ? cuenta.getMoneda() : s.moneda();
        if (!ServicioGastos.CUENTAS_ORIGEN.contains(cuenta.getTipo())) {
            errores.put("cuentaId", "un gasto solo se puede pagar con ahorros, tarjeta de crédito o fiducuenta");
        } else if (!cuenta.isActiva() && (actual == null || !Objects.equals(actual.getCuenta().getId(), cuenta.getId()))) {
            errores.put("cuentaId", "la cuenta está inactiva");
        } else if (!ServicioGastos.monedaPermitida(cuenta, moneda)) {
            boolean tarjetaEnPesos = cuenta.getTipo() == TipoCuenta.TARJETA_CREDITO && !ServicioGastos.USD.equals(cuenta.getMoneda());
            errores.put("moneda", tarjetaEnPesos
                    ? "la tarjeta acepta gastos en " + cuenta.getMoneda() + " o USD"
                    : "debe ser la moneda de la cuenta (" + cuenta.getMoneda() + ")");
        }
        if (s.proximaFecha() == null && actual == null) {
            errores.put("proximaFecha", "es obligatoria");
        }
        if (s.fechaFin() != null && s.proximaFecha() != null && s.fechaFin().isBefore(s.proximaFecha())) {
            errores.put("fechaFin", "no puede ser anterior a la próxima fecha de pago");
        }
        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
        return moneda;
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    private GastoProgramado buscarPropio(Long id) {
        return repositorio.findByIdAndUsuarioId(id, usuarioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Gasto programado no encontrado"));
    }

    private Categoria categoriaPropia(Long usuarioId, Long id) {
        return categorias.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new DatosInvalidosException(Map.of("categoriaId", "categoría no encontrada")));
    }

    private Cuenta cuentaPropia(Long usuarioId, Long id) {
        return cuentas.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new DatosInvalidosException(Map.of("cuentaId", "cuenta no encontrada")));
    }
}
