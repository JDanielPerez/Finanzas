package com.GestionDinero.finanzas.cuentas;

import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
import com.GestionDinero.finanzas.comun.web.ConflictoException;
import com.GestionDinero.finanzas.comun.web.DatosInvalidosException;
import com.GestionDinero.finanzas.comun.web.RecursoNoEncontradoException;
import com.GestionDinero.finanzas.tasacambio.ServicioTrm;
import com.GestionDinero.finanzas.tasacambio.Trm;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class ServicioCuentas {

    private final CuentaRepositorio repositorio;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;
    private final ServicioTrm servicioTrm;

    @Transactional(readOnly = true)
    public List<CuentaRespuesta> listar(TipoCuenta tipo) {
        Long usuarioId = usuarioActual.id();
        List<Cuenta> cuentas = tipo == null
                ? repositorio.findAllByUsuarioIdOrderByTipoAscNombreAsc(usuarioId)
                : repositorio.findAllByUsuarioIdAndTipoOrderByNombreAsc(usuarioId, tipo);
        LocalDate hoy = LocalDate.now(reloj);
        Trm trm = cuentas.stream().anyMatch(c -> c.getDeudaUsd() != null) ? servicioTrm.actual().orElse(null) : null;
        return cuentas.stream().map(c -> CuentaRespuesta.de(c, hoy, trm)).toList();
    }

    @Transactional(readOnly = true)
    public CuentaRespuesta obtener(Long id) {
        return responder(buscarPropia(id));
    }

    /** Totales por moneda de las cuentas activas. */
    @Transactional(readOnly = true)
    public List<ResumenCuentas> resumen() {
        Map<String, BigDecimal[]> porMoneda = new TreeMap<>();
        for (Cuenta c : repositorio.findAllByUsuarioIdAndActivaTrue(usuarioActual.id())) {
            sumar(porMoneda, c.getMoneda(), c.getTipo().esPasivo(), c.getSaldo());
            if (c.getDeudaUsd() != null) {
                sumar(porMoneda, "USD", true, c.getDeudaUsd());
            }
        }
        return porMoneda.entrySet().stream()
                .map(e -> new ResumenCuentas(e.getKey(), e.getValue()[0], e.getValue()[1],
                        e.getValue()[0].subtract(e.getValue()[1])))
                .toList();
    }

    private static void sumar(Map<String, BigDecimal[]> porMoneda, String moneda, boolean pasivo, BigDecimal valor) {
        BigDecimal[] t = porMoneda.computeIfAbsent(moneda, m -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        int i = pasivo ? 1 : 0;
        t[i] = t[i].add(valor);
    }

    @Transactional
    public CuentaRespuesta crear(SolicitudCuenta solicitud) {
        ReglasDeCuenta.validar(solicitud);
        Long usuarioId = usuarioActual.id();
        String nombre = solicitud.nombre().trim();
        validarNombreLibre(usuarioId, nombre);
        Cuenta cuenta = new Cuenta();
        cuenta.setUsuarioId(usuarioId);
        cuenta.setTipo(solicitud.tipo());
        aplicar(cuenta, solicitud, nombre);
        cuenta.setActiva(solicitud.activa() == null || solicitud.activa());
        return responder(repositorio.save(cuenta));
    }

    @Transactional
    public CuentaRespuesta actualizar(Long id, SolicitudCuenta solicitud) {
        Cuenta cuenta = buscarPropia(id);
        if (cuenta.getTipo() != solicitud.tipo()) {
            throw new DatosInvalidosException(Map.of("tipo", "no se puede cambiar el tipo de una cuenta"));
        }
        ReglasDeCuenta.validar(solicitud);
        String nombre = solicitud.nombre().trim();
        if (!cuenta.getNombre().equalsIgnoreCase(nombre)) {
            validarNombreLibre(cuenta.getUsuarioId(), nombre);
        }
        aplicar(cuenta, solicitud, nombre);
        if (solicitud.activa() != null) {
            cuenta.setActiva(solicitud.activa());
        }
        return responder(cuenta);
    }

    /** Con flush para que, si tiene ingresos o gastos asociados, el error de la FK salga aquí y se responda 409. */
    @Transactional
    public void eliminar(Long id) {
        repositorio.delete(buscarPropia(id));
        repositorio.flush();
    }

    private void aplicar(Cuenta c, SolicitudCuenta s, String nombre) {
        c.setNombre(nombre);
        c.setEntidad(s.entidad() == null || s.entidad().isBlank() ? null : s.entidad().trim());
        c.setUltimosDigitos(s.ultimosDigitos());
        c.setMoneda(s.moneda() == null ? "COP" : s.moneda());
        c.setSaldo(s.saldo());
        c.setDeudaUsd(s.deudaUsd() == null || s.deudaUsd().signum() == 0 ? null : s.deudaUsd());
        c.setTasaEa(s.tasaEa());
        c.setCupo(s.cupo());
        c.setDiaCorte(s.diaCorte());
        c.setDiaPago(s.diaPago());
        c.setFechaApertura(s.fechaApertura());
        c.setFechaVencimiento(s.fechaVencimiento());
    }

    private CuentaRespuesta responder(Cuenta c) {
        Trm trm = c.getDeudaUsd() != null ? servicioTrm.actual().orElse(null) : null;
        return CuentaRespuesta.de(c, LocalDate.now(reloj), trm);
    }

    private Cuenta buscarPropia(Long id) {
        return repositorio.findByIdAndUsuarioId(id, usuarioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Cuenta no encontrada"));
    }

    private void validarNombreLibre(Long usuarioId, String nombre) {
        if (repositorio.existsByUsuarioIdAndNombreIgnoreCase(usuarioId, nombre)) {
            throw new ConflictoException("Ya tienes una cuenta con ese nombre");
        }
    }
}
