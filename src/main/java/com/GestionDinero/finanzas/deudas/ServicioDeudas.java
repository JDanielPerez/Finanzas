package com.GestionDinero.finanzas.deudas;

import com.GestionDinero.finanzas.categorias.Categoria;
import com.GestionDinero.finanzas.categorias.CategoriaRepositorio;
import com.GestionDinero.finanzas.categorias.TipoCategoria;
import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
import com.GestionDinero.finanzas.comun.web.ConflictoException;
import com.GestionDinero.finanzas.comun.web.DatosInvalidosException;
import com.GestionDinero.finanzas.comun.web.RecursoNoEncontradoException;
import com.GestionDinero.finanzas.cuentas.Cuenta;
import com.GestionDinero.finanzas.cuentas.CuentaRepositorio;
import com.GestionDinero.finanzas.gastos.GastoRespuesta;
import com.GestionDinero.finanzas.gastos.ServicioGastos;
import com.GestionDinero.finanzas.gastos.SolicitudGasto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Deudas: CRUD, registrar pagos (cuota o abono extra a capital) y deshacer el último.
 *
 * <p>Un pago baja el saldo de la deuda solo en su parte de capital. Si se indica la cuenta con que se
 * pagó, además se crea un gasto por el monto total con {@link ServicioGastos} (resta del saldo de la
 * cuenta, o suma a la deuda de la tarjeta), así el flujo de caja y los presupuestos lo ven. Ese gasto
 * queda amarrado al pago: no se edita desde Gastos, se corrige deshaciendo el pago aquí.</p>
 */
@Service
@RequiredArgsConstructor
public class ServicioDeudas {

    /** Primero las que hay que pagar (por fecha), luego las sin fecha y al final las saldadas. */
    private static final Comparator<Deuda> ORDEN = Comparator
            .comparing(Deuda::saldada)
            .thenComparing(Deuda::getProximaCuota, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Deuda::getNombre, String.CASE_INSENSITIVE_ORDER);

    private final DeudaRepositorio repositorio;
    private final AbonoDeudaRepositorio abonos;
    private final CategoriaRepositorio categorias;
    private final CuentaRepositorio cuentas;
    private final ServicioGastos servicioGastos;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public List<DeudaRespuesta> listar() {
        Long usuarioId = usuarioActual.id();
        Map<Long, BigDecimal> pagado = new HashMap<>();
        for (Object[] fila : abonos.totalPagadoPorDeuda(usuarioId)) {
            pagado.put((Long) fila[0], (BigDecimal) fila[1]);
        }
        LocalDate hoy = hoy();
        return repositorio.todas(usuarioId).stream()
                .sorted(ORDEN)
                .map(d -> DeudaRespuesta.de(d, hoy, pagado.get(d.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public DeudaRespuesta obtener(Long id) {
        return respuesta(buscarPropia(id));
    }

    @Transactional(readOnly = true)
    public List<AbonoRespuesta> abonos(Long id) {
        buscarPropia(id);
        return abonos.deDeuda(usuarioActual.id(), id).stream().map(AbonoRespuesta::de).toList();
    }

    @Transactional
    public DeudaRespuesta crear(SolicitudDeuda s) {
        Long usuarioId = usuarioActual.id();
        Deuda d = new Deuda();
        d.setUsuarioId(usuarioId);
        aplicar(d, s, usuarioId);
        return respuesta(repositorio.save(d));
    }

    @Transactional
    public DeudaRespuesta actualizar(Long id, SolicitudDeuda s) {
        Deuda d = buscarPropia(id);
        aplicar(d, s, d.getUsuarioId());
        return respuesta(d);
    }

    /** Se borran sus pagos; los gastos que esos pagos crearon se conservan como gastos normales. */
    @Transactional
    public void eliminar(Long id) {
        repositorio.delete(buscarPropia(id));
    }

    /**
     * Registra un pago. Reparte el monto en cargos, intereses y capital (o usa el reparto del extracto),
     * baja el saldo, avanza la próxima cuota si es una CUOTA y, si se indica la cuenta, crea el gasto.
     */
    @Transactional
    public RespuestaAbono registrarAbono(Long id, SolicitudAbono s) {
        return registrar(buscarPropia(id), s, null);
    }

    /**
     * Registra el pago que hace una transferencia (lo llama {@code transferencias}): mismas reglas que un pago
     * normal, sin cuenta (la transferencia ya mueve el dinero de la cuenta origen) y enlazado a ella.
     */
    @Transactional
    public AbonoRespuesta registrarPagoDeTransferencia(Long deudaId, LocalDate fecha, TipoAbono tipo, BigDecimal monto,
                                                       String descripcion, Long transferenciaId) {
        Deuda d = buscarPropia(deudaId);
        SolicitudAbono s = new SolicitudAbono(fecha, tipo, monto, null, null, null, null, null, null, descripcion, null);
        return registrar(d, s, Objects.requireNonNull(transferenciaId)).abono();
    }

    /**
     * Deshace el pago de una transferencia (lo llama {@code transferencias} al editarla o eliminarla). Igual que
     * desde Deudas, solo si es el último pago de la deuda. Si la deuda ya no existe no hay nada que deshacer.
     */
    @Transactional
    public void deshacerPagoDeTransferencia(Long transferenciaId) {
        abonos.findByUsuarioIdAndTransferenciaId(usuarioActual.id(), transferenciaId)
                .ifPresent(a -> deshacer(a.getDeuda(), a,
                        "Solo se puede cambiar o eliminar una transferencia a una deuda si es el último pago de esa deuda."));
    }

    private RespuestaAbono registrar(Deuda d, SolicitudAbono s, Long transferenciaId) {
        if (d.saldada()) {
            throw new ConflictoException("Esta deuda ya está saldada.");
        }
        Map<String, String> errores = new LinkedHashMap<>();
        if (s.fecha().isAfter(hoy())) {
            errores.put("fecha", "no puede ser una fecha futura");
        }

        // Reparto del pago
        BigDecimal capital;
        BigDecimal intereses;
        BigDecimal cargos;
        int detalle = (s.capital() == null ? 0 : 1) + (s.intereses() == null ? 0 : 1) + (s.cargos() == null ? 0 : 1);
        if (detalle == 3) {
            capital = s.capital();
            intereses = s.intereses();
            cargos = s.cargos();
            if (capital.add(intereses).add(cargos).compareTo(s.monto()) != 0) {
                errores.put("capital", "capital + intereses + cargos debe ser igual al monto pagado");
            }
        } else if (detalle != 0) {
            errores.put("capital", "indica capital, intereses y cargos, o ninguno para calcularlos");
            capital = intereses = cargos = BigDecimal.ZERO;
        } else if (s.tipo() == TipoAbono.ABONO_CAPITAL) {
            capital = s.monto();
            intereses = cargos = BigDecimal.ZERO.setScale(2);
        } else {
            cargos = d.cargos().min(s.monto());
            BigDecimal interesMes = Amortizacion.interesMes(d.getSaldo(), Amortizacion.tasaMensual(d.getTasaEa()));
            intereses = interesMes.min(s.monto().subtract(cargos));
            capital = s.monto().subtract(cargos).subtract(intereses);
        }
        if (errores.isEmpty() && capital.compareTo(d.getSaldo()) > 0) {
            BigDecimal maximo = d.getSaldo().add(intereses).add(cargos);
            errores.put("monto", "supera lo que falta por pagar; el máximo es " + maximo.toPlainString()
                    + " (" + d.getSaldo().toPlainString() + " de capital" + (maximo.compareTo(d.getSaldo()) > 0 ? " más intereses y cargos" : "") + ")");
        }
        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }

        AbonoDeuda a = new AbonoDeuda();
        a.setUsuarioId(d.getUsuarioId());
        a.setDeuda(d);
        a.setFecha(s.fecha());
        a.setTipo(s.tipo());
        a.setMonto(s.monto());
        a.setCapital(capital);
        a.setIntereses(intereses);
        a.setCargos(cargos);
        a.setSaldoAnterior(d.getSaldo());
        a.setProximaCuotaAnterior(d.getProximaCuota());
        a.setCuotaAnterior(d.getCuota());
        a.setTransferenciaId(transferenciaId);

        // Efecto en la deuda
        BigDecimal saldoAntes = d.getSaldo();
        d.setSaldo(d.getSaldo().subtract(capital));
        if (s.tipo() == TipoAbono.CUOTA) {
            d.avanzarCuota();
        } else if (s.reducir() == ReducirCon.CUOTA && d.getCuota() != null && !d.saldada()) {
            recalcularCuota(d, saldoAntes);
        }
        if (d.saldada()) {
            d.setProximaCuota(null);
        }

        // Gasto en la cuenta con que se pagó
        if (s.cuentaId() != null) {
            Long categoriaId = s.categoriaId() != null ? s.categoriaId() : d.getCategoria() == null ? null : d.getCategoria().getId();
            if (categoriaId == null) {
                throw new DatosInvalidosException(Map.of("categoriaId", "elige la categoría de gastos del pago"));
            }
            String descripcion = s.descripcion() != null && !s.descripcion().isBlank() ? s.descripcion().trim()
                    : (s.tipo() == TipoAbono.CUOTA ? "Cuota " : "Abono a capital ") + d.getNombre();
            GastoRespuesta gasto = servicioGastos.crearPagoDeuda(new SolicitudGasto(s.fecha(), s.monto(), d.getMoneda(),
                    descripcion.length() > 160 ? descripcion.substring(0, 160) : descripcion,
                    categoriaId, s.cuentaId(), s.afectaSaldo()), d.getId());
            a.setGastoId(gasto.id());
        }

        abonos.save(a);
        return new RespuestaAbono(AbonoRespuesta.de(a), respuesta(d));
    }

    /**
     * Deshace un pago: devuelve el capital al saldo, restaura la próxima cuota y la cuota que había, y
     * elimina el gasto (su efecto en la cuenta se revierte). Solo el último pago registrado, para que
     * deshacer sea exacto.
     */
    @Transactional
    public DeudaRespuesta deshacerAbono(Long id, Long abonoId) {
        Deuda d = buscarPropia(id);
        Long usuarioId = d.getUsuarioId();
        AbonoDeuda a = abonos.findByIdAndUsuarioIdAndDeudaId(abonoId, usuarioId, id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pago no encontrado"));
        if (a.getTransferenciaId() != null) {
            throw new ConflictoException("Este pago se hizo con una transferencia. Para corregirlo, edita o elimina la transferencia.");
        }
        deshacer(d, a, "Solo se puede deshacer el último pago registrado.");
        return respuesta(d);
    }

    private void deshacer(Deuda d, AbonoDeuda a, String siNoEsElUltimo) {
        AbonoDeuda ultimo = abonos.findFirstByUsuarioIdAndDeudaIdOrderByIdDesc(d.getUsuarioId(), d.getId()).orElseThrow();
        if (!ultimo.getId().equals(a.getId())) {
            throw new ConflictoException(siNoEsElUltimo);
        }
        d.setSaldo(d.getSaldo().add(a.getCapital()));
        d.setProximaCuota(a.getProximaCuotaAnterior());
        d.setCuota(a.getCuotaAnterior());
        if (a.getGastoId() != null) {
            servicioGastos.eliminarPagoDeuda(a.getGastoId());
        }
        abonos.delete(a);
    }

    /** Abono extra que reduce la cuota: misma cantidad de cuotas restantes que antes del abono. */
    private static void recalcularCuota(Deuda d, BigDecimal saldoAntes) {
        double tm = Amortizacion.tasaMensual(d.getTasaEa());
        double pago = d.getCuota().subtract(d.cargos()).doubleValue();
        Integer restantes = Amortizacion.cuotasRestantes(saldoAntes.doubleValue(), tm, pago);
        if (restantes == null || restantes == 0) {
            return;
        }
        double nueva = Amortizacion.cuotaFija(d.getSaldo().doubleValue(), tm, restantes);
        d.setCuota(Amortizacion.dinero(nueva).add(d.cargos()));
    }

    private void aplicar(Deuda d, SolicitudDeuda s, Long usuarioId) {
        Map<String, String> errores = new LinkedHashMap<>();
        String moneda = s.moneda() == null ? "COP" : s.moneda();
        BigDecimal cargos = s.cargosMensuales() == null || s.cargosMensuales().signum() == 0 ? null : s.cargosMensuales();
        if (cargos != null && s.cuota() == null) {
            errores.put("cargosMensuales", "solo aplica si la deuda tiene cuota");
        } else if (cargos != null && cargos.compareTo(s.cuota()) >= 0) {
            errores.put("cargosMensuales", "deben ser menores que la cuota");
        }
        if (s.proximaCuota() != null && s.cuota() == null) {
            errores.put("cuota", "indica la cuota para programar el próximo pago");
        }

        Cuenta cuenta = null;
        if (s.cuentaId() != null) {
            cuenta = cuentas.findByIdAndUsuarioId(s.cuentaId(), usuarioId).orElse(null);
            boolean igualQueAntes = d.getCuenta() != null && Objects.equals(d.getCuenta().getId(), s.cuentaId());
            if (cuenta == null) {
                errores.put("cuentaId", "cuenta no encontrada");
            } else if (!ServicioGastos.CUENTAS_ORIGEN.contains(cuenta.getTipo())) {
                errores.put("cuentaId", "solo se puede pagar con ahorros, tarjeta de crédito o fiducuenta");
            } else if (!cuenta.isActiva() && !igualQueAntes) {
                errores.put("cuentaId", "la cuenta está inactiva");
            } else if (!ServicioGastos.monedaPermitida(cuenta, moneda)) {
                errores.put("cuentaId", "la cuenta no acepta pagos en " + moneda);
            }
        }
        Categoria categoria = null;
        if (s.categoriaId() != null) {
            categoria = categorias.findByIdAndUsuarioId(s.categoriaId(), usuarioId).orElse(null);
            boolean igualQueAntes = d.getCategoria() != null && Objects.equals(d.getCategoria().getId(), s.categoriaId());
            if (categoria == null) {
                errores.put("categoriaId", "categoría no encontrada");
            } else if (categoria.getTipo() != TipoCategoria.GASTO) {
                errores.put("categoriaId", "debe ser una categoría de gastos");
            } else if (!categoria.isActiva() && !igualQueAntes) {
                errores.put("categoriaId", "la categoría está inactiva");
            }
        }
        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }

        d.setTipo(s.tipo());
        d.setNombre(s.nombre().trim());
        d.setAcreedor(s.acreedor() == null || s.acreedor().isBlank() ? null : s.acreedor().trim());
        d.setMoneda(moneda);
        d.setMontoInicial(s.montoInicial());
        d.setSaldo(s.saldo());
        d.setTasaEa(s.tasaEa());
        d.setCuota(s.cuota());
        d.setCargosMensuales(cargos);
        // El día de referencia solo cambia cuando cambia la fecha (un 31 que hoy está en el 28 de febrero lo conserva).
        if (s.proximaCuota() == null) {
            d.setDiaPago(null);
        } else if (!s.proximaCuota().equals(d.getProximaCuota()) || d.getDiaPago() == null) {
            d.setDiaPago(s.proximaCuota().getDayOfMonth());
        }
        d.setProximaCuota(d.saldada() ? null : s.proximaCuota());
        d.setFechaInicio(s.fechaInicio());
        d.setPlazoMeses(s.plazoMeses());
        d.setCuenta(cuenta);
        d.setCategoria(categoria);
        d.setNotas(s.notas() == null || s.notas().isBlank() ? null : s.notas().trim());
    }

    private DeudaRespuesta respuesta(Deuda d) {
        return DeudaRespuesta.de(d, hoy(), abonos.totalPagado(d.getUsuarioId(), d.getId()));
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    private Deuda buscarPropia(Long id) {
        return repositorio.findByIdAndUsuarioId(id, usuarioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Deuda no encontrada"));
    }
}
