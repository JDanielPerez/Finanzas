package com.GestionDinero.finanzas.transferencias;

import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
import com.GestionDinero.finanzas.comun.web.DatosInvalidosException;
import com.GestionDinero.finanzas.comun.web.RecursoNoEncontradoException;
import com.GestionDinero.finanzas.cuentas.Cuenta;
import com.GestionDinero.finanzas.cuentas.CuentaRepositorio;
import com.GestionDinero.finanzas.cuentas.TipoCuenta;
import com.GestionDinero.finanzas.deudas.Deuda;
import com.GestionDinero.finanzas.deudas.DeudaRepositorio;
import com.GestionDinero.finanzas.deudas.ServicioDeudas;
import com.GestionDinero.finanzas.deudas.TipoAbono;
import com.GestionDinero.finanzas.gastos.ServicioGastos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Transferencias entre productos del usuario y su efecto en los saldos. No crean ingresos ni gastos.
 *
 * <ul>
 *   <li>Origen: el monto se resta del saldo; si es una tarjeta de crédito (avance) suma a su deuda.</li>
 *   <li>Cuenta destino: el monto destino se suma al saldo; si es una tarjeta de crédito baja su deuda en la
 *       moneda destino (COP en {@code saldo}, USD en {@code deudaUsd}).</li>
 *   <li>Deuda destino: se registra un pago de la deuda ({@link ServicioDeudas}) sin gasto, enlazado a la
 *       transferencia.</li>
 *   <li>Editar: se revierte el efecto anterior y se aplica el nuevo. Eliminar: se revierte.</li>
 * </ul>
 * Igual que en gastos, no se bloquea un saldo negativo: el registro refleja lo que ya pasó.
 */
@Service
@RequiredArgsConstructor
public class ServicioTransferencias {

    private static final String COP = "COP";
    private static final String USD = "USD";

    private final TransferenciaRepositorio repositorio;
    private final CuentaRepositorio cuentas;
    private final DeudaRepositorio deudas;
    private final ServicioDeudas servicioDeudas;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public List<TransferenciaRespuesta> listar(YearMonth mes, Long cuentaId) {
        LocalDate desde = mes == null ? null : mes.atDay(1);
        LocalDate hasta = mes == null ? null : mes.atEndOfMonth();
        return repositorio.buscar(usuarioActual.id(), desde, hasta, cuentaId).stream()
                .map(TransferenciaRespuesta::de).toList();
    }

    @Transactional(readOnly = true)
    public TransferenciaRespuesta obtener(Long id) {
        return TransferenciaRespuesta.de(buscarPropia(id));
    }

    @Transactional
    public TransferenciaRespuesta crear(SolicitudTransferencia s) {
        Transferencia t = new Transferencia();
        t.setUsuarioId(usuarioActual.id());
        aplicar(t, s, null);
        efectoEnCuentas(t, +1);
        repositorio.save(t);
        registrarPagoDeuda(t);
        return TransferenciaRespuesta.de(t);
    }

    @Transactional
    public TransferenciaRespuesta actualizar(Long id, SolicitudTransferencia s) {
        Transferencia t = buscarPropia(id);
        Destino anterior = new Destino(t.getCuentaOrigen(), t.getCuentaDestino());
        // Se valida antes de revertir para no tocar nada si la solicitud es inválida.
        Datos datos = validar(s, t.getUsuarioId(), anterior);
        efectoEnCuentas(t, -1);
        servicioDeudas.deshacerPagoDeTransferencia(t.getId());
        poner(t, s, datos);
        efectoEnCuentas(t, +1);
        registrarPagoDeuda(t);
        return TransferenciaRespuesta.de(t);
    }

    @Transactional
    public void eliminar(Long id) {
        Transferencia t = buscarPropia(id);
        efectoEnCuentas(t, -1);
        servicioDeudas.deshacerPagoDeTransferencia(t.getId());
        repositorio.delete(t);
    }

    private void aplicar(Transferencia t, SolicitudTransferencia s, Destino anterior) {
        poner(t, s, validar(s, t.getUsuarioId(), anterior));
    }

    private static void poner(Transferencia t, SolicitudTransferencia s, Datos d) {
        t.setFecha(s.fecha());
        t.setCuentaOrigen(d.origen());
        t.setMonto(s.monto());
        t.setMoneda(d.origen().getMoneda());
        t.setCuentaDestino(d.cuentaDestino());
        t.setDeuda(d.deuda());
        t.setMonedaDestino(d.monedaDestino());
        t.setMontoDestino(d.montoDestino());
        t.setTrm(d.trm());
        t.setTipoAbono(d.tipoAbono());
        t.setDescripcion(s.descripcion() == null || s.descripcion().isBlank() ? null : s.descripcion().trim());
    }

    private void registrarPagoDeuda(Transferencia t) {
        if (t.getDeuda() == null) {
            return;
        }
        String descripcion = t.getDescripcion() != null ? t.getDescripcion()
                : "Transferencia desde " + t.getCuentaOrigen().getNombre();
        servicioDeudas.registrarPagoDeTransferencia(t.getDeuda().getId(), t.getFecha(), t.getTipoAbono(),
                t.getMontoDestino(), descripcion.length() > 160 ? descripcion.substring(0, 160) : descripcion, t.getId());
    }

    /**
     * Aplica (signo +1) o revierte (−1) la transferencia en las cuentas. El pago de la deuda destino lo
     * maneja {@link ServicioDeudas}.
     */
    private static void efectoEnCuentas(Transferencia t, int signo) {
        BigDecimal sale = signo > 0 ? t.getMonto() : t.getMonto().negate();
        Cuenta o = t.getCuentaOrigen();
        o.setSaldo(o.getTipo() == TipoCuenta.TARJETA_CREDITO ? o.getSaldo().add(sale) : o.getSaldo().subtract(sale));

        Cuenta d = t.getCuentaDestino();
        if (d == null) {
            return;
        }
        BigDecimal entra = signo > 0 ? t.getMontoDestino() : t.getMontoDestino().negate();
        if (d.getTipo() != TipoCuenta.TARJETA_CREDITO) {
            d.setSaldo(d.getSaldo().add(entra));
        } else if (t.getMonedaDestino().equals(d.getMoneda())) {
            d.setSaldo(d.getSaldo().subtract(entra));
        } else {
            BigDecimal deuda = (d.getDeudaUsd() == null ? BigDecimal.ZERO : d.getDeudaUsd()).subtract(entra);
            d.setDeudaUsd(deuda.signum() == 0 ? null : deuda);
        }
    }

    /** Cuentas que tenía la transferencia antes de editarla (se pueden conservar aunque estén inactivas). */
    private record Destino(Cuenta origen, Cuenta cuentaDestino) {
    }

    private record Datos(Cuenta origen, Cuenta cuentaDestino, Deuda deuda, String monedaDestino,
                         BigDecimal montoDestino, BigDecimal trm, TipoAbono tipoAbono) {
    }

    private Datos validar(SolicitudTransferencia s, Long usuarioId, Destino anterior) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (s.fecha().isAfter(LocalDate.now(reloj))) {
            errores.put("fecha", "no puede ser una fecha futura");
        }

        Cuenta origen = cuentas.findByIdAndUsuarioId(s.cuentaOrigenId(), usuarioId)
                .orElseThrow(() -> new DatosInvalidosException(Map.of("cuentaOrigenId", "cuenta no encontrada")));
        if (!origen.isActiva() && (anterior == null || !mismaCuenta(anterior.origen(), origen))) {
            errores.put("cuentaOrigenId", "la cuenta está inactiva");
        }

        Cuenta destino = null;
        Deuda deuda = null;
        if (s.cuentaDestinoId() == null && s.deudaId() == null) {
            errores.put("cuentaDestinoId", "elige la cuenta o la deuda a la que va el dinero");
        } else if (s.cuentaDestinoId() != null && s.deudaId() != null) {
            errores.put("deudaId", "elige una cuenta o una deuda, no las dos");
        } else if (s.cuentaDestinoId() != null) {
            destino = cuentas.findByIdAndUsuarioId(s.cuentaDestinoId(), usuarioId).orElse(null);
            if (destino == null) {
                errores.put("cuentaDestinoId", "cuenta no encontrada");
            } else if (destino.getId().equals(origen.getId())) {
                errores.put("cuentaDestinoId", "debe ser distinta de la cuenta origen");
            } else if (!destino.isActiva() && (anterior == null || !mismaCuenta(anterior.cuentaDestino(), destino))) {
                errores.put("cuentaDestinoId", "la cuenta está inactiva");
            }
        } else {
            deuda = deudas.findByIdAndUsuarioId(s.deudaId(), usuarioId).orElse(null);
            if (deuda == null) {
                errores.put("deudaId", "deuda no encontrada");
            }
        }

        TipoAbono tipoAbono = null;
        if (deuda != null) {
            tipoAbono = s.tipoAbono() == null ? TipoAbono.CUOTA : s.tipoAbono();
        } else if (s.tipoAbono() != null && s.deudaId() == null) {
            errores.put("tipoAbono", "solo aplica al pagar una deuda");
        }

        // Moneda en que llega el dinero
        String monedaDestino = null;
        if (deuda != null) {
            monedaDestino = deuda.getMoneda();
            if (s.monedaDestino() != null && !s.monedaDestino().equals(monedaDestino)) {
                errores.put("monedaDestino", "debe ser la moneda de la deuda (" + monedaDestino + ")");
            }
        } else if (destino != null) {
            monedaDestino = s.monedaDestino() == null ? destino.getMoneda() : s.monedaDestino();
            if (!ServicioGastos.monedaPermitida(destino, monedaDestino)) {
                boolean tarjetaEnPesos = destino.getTipo() == TipoCuenta.TARJETA_CREDITO && !USD.equals(destino.getMoneda());
                errores.put("monedaDestino", tarjetaEnPesos
                        ? "la tarjeta tiene deuda en " + destino.getMoneda() + " o USD"
                        : "debe ser la moneda de la cuenta destino (" + destino.getMoneda() + ")");
                monedaDestino = null;
            }
        }

        // Cuánto llega y la TRM
        BigDecimal montoDestino = null;
        BigDecimal trm = null;
        if (monedaDestino != null) {
            String monedaOrigen = origen.getMoneda();
            if (monedaOrigen.equals(monedaDestino)) {
                if (s.montoDestino() != null && s.montoDestino().compareTo(s.monto()) != 0) {
                    errores.put("montoDestino", "en la misma moneda debe ser igual al monto");
                }
                montoDestino = s.monto();
            } else if (s.montoDestino() == null) {
                errores.put("montoDestino", "indica cuánto llega en " + monedaDestino);
            } else {
                montoDestino = s.montoDestino();
                trm = trm(monedaOrigen, s.monto(), monedaDestino, montoDestino);
            }
        }

        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
        return new Datos(origen, destino, deuda, monedaDestino, montoDestino, trm, tipoAbono);
    }

    /** Pesos por dólar si el cambio es entre COP y USD; null para otros pares. */
    static BigDecimal trm(String monedaOrigen, BigDecimal monto, String monedaDestino, BigDecimal montoDestino) {
        if (COP.equals(monedaOrigen) && USD.equals(monedaDestino)) {
            return monto.divide(montoDestino, 2, RoundingMode.HALF_UP);
        }
        if (USD.equals(monedaOrigen) && COP.equals(monedaDestino)) {
            return montoDestino.divide(monto, 2, RoundingMode.HALF_UP);
        }
        return null;
    }

    private static boolean mismaCuenta(Cuenta a, Cuenta b) {
        return a != null && Objects.equals(a.getId(), b.getId());
    }

    private Transferencia buscarPropia(Long id) {
        return repositorio.findByIdAndUsuarioId(id, usuarioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Transferencia no encontrada"));
    }
}
