package com.GestionDinero.finanzas.ingresos;

import com.GestionDinero.finanzas.categorias.Categoria;
import com.GestionDinero.finanzas.categorias.CategoriaRepositorio;
import com.GestionDinero.finanzas.categorias.TipoCategoria;
import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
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
 * Ingresos y su efecto en el saldo de las cuentas.
 *
 * <ul>
 *   <li>Crear con afectaSaldo: saldo de la cuenta += monto.</li>
 *   <li>Editar: se revierte el efecto anterior (en la cuenta anterior) y se aplica el nuevo,
 *       así cambiar monto, cuenta o afectaSaldo deja los saldos correctos.</li>
 *   <li>Eliminar con afectaSaldo: saldo de la cuenta −= monto.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ServicioIngresos {

    /** Cuentas que pueden recibir un ingreso. Tarjetas y CDT no reciben ingresos directos. */
    static final Set<TipoCuenta> CUENTAS_DESTINO = EnumSet.of(TipoCuenta.AHORROS, TipoCuenta.FIDUCUENTA, TipoCuenta.BROKER);

    private final IngresoRepositorio repositorio;
    private final CategoriaRepositorio categorias;
    private final CuentaRepositorio cuentas;
    private final UsuarioActual usuarioActual;
    private final Clock reloj;

    @Transactional(readOnly = true)
    public List<IngresoRespuesta> listar(FiltroIngresos filtro) {
        return buscar(filtro).stream().map(IngresoRespuesta::de).toList();
    }

    @Transactional(readOnly = true)
    public List<TotalesIngresos> totales(FiltroIngresos filtro) {
        Map<String, Map<Long, List<Ingreso>>> porMoneda = new TreeMap<>();
        for (Ingreso i : buscar(filtro)) {
            porMoneda.computeIfAbsent(i.getCuenta().getMoneda(), m -> new LinkedHashMap<>())
                    .computeIfAbsent(i.getCategoria().getId(), c -> new ArrayList<>())
                    .add(i);
        }
        List<TotalesIngresos> resultado = new ArrayList<>();
        porMoneda.forEach((moneda, grupos) -> {
            List<TotalesIngresos.PorCategoria> detalle = grupos.values().stream()
                    .map(lista -> new TotalesIngresos.PorCategoria(
                            lista.getFirst().getCategoria().getId(),
                            lista.getFirst().getCategoria().getNombre(),
                            suma(lista), lista.size()))
                    .sorted(Comparator.comparing(TotalesIngresos.PorCategoria::total).reversed())
                    .toList();
            BigDecimal total = detalle.stream().map(TotalesIngresos.PorCategoria::total).reduce(BigDecimal.ZERO, BigDecimal::add);
            long cantidad = detalle.stream().mapToLong(TotalesIngresos.PorCategoria::cantidad).sum();
            resultado.add(new TotalesIngresos(moneda, total, cantidad, detalle));
        });
        return resultado;
    }

    @Transactional(readOnly = true)
    public IngresoRespuesta obtener(Long id) {
        return IngresoRespuesta.de(buscarPropio(id));
    }

    @Transactional
    public IngresoRespuesta crear(SolicitudIngreso s) {
        Long usuarioId = usuarioActual.id();
        Categoria categoria = categoriaPropia(usuarioId, s.categoriaId());
        Cuenta cuenta = cuentaPropia(usuarioId, s.cuentaId());
        validar(s, categoria, cuenta, null);

        Ingreso ingreso = new Ingreso();
        ingreso.setUsuarioId(usuarioId);
        aplicar(ingreso, s, categoria, cuenta);
        efectoEnSaldo(ingreso, +1);
        return IngresoRespuesta.de(repositorio.save(ingreso));
    }

    @Transactional
    public IngresoRespuesta actualizar(Long id, SolicitudIngreso s) {
        Ingreso ingreso = buscarPropio(id);
        Long usuarioId = ingreso.getUsuarioId();
        Categoria categoria = categoriaPropia(usuarioId, s.categoriaId());
        Cuenta cuenta = cuentaPropia(usuarioId, s.cuentaId());
        validar(s, categoria, cuenta, ingreso);

        efectoEnSaldo(ingreso, -1);
        aplicar(ingreso, s, categoria, cuenta);
        efectoEnSaldo(ingreso, +1);
        return IngresoRespuesta.de(ingreso);
    }

    @Transactional
    public void eliminar(Long id) {
        Ingreso ingreso = buscarPropio(id);
        efectoEnSaldo(ingreso, -1);
        repositorio.delete(ingreso);
    }

    private List<Ingreso> buscar(FiltroIngresos f) {
        LocalDate desde = f.mes() == null ? null : f.mes().atDay(1);
        LocalDate hasta = f.mes() == null ? null : f.mes().atEndOfMonth();
        return repositorio.buscar(usuarioActual.id(), desde, hasta, f.categoriaId(), f.cuentaId());
    }

    private void aplicar(Ingreso i, SolicitudIngreso s, Categoria categoria, Cuenta cuenta) {
        i.setFecha(s.fecha());
        i.setMonto(s.monto());
        i.setDescripcion(s.descripcion() == null || s.descripcion().isBlank() ? null : s.descripcion().trim());
        i.setCategoria(categoria);
        i.setCuenta(cuenta);
        i.setAfectaSaldo(s.afectaSaldo() == null || s.afectaSaldo());
    }

    /** Suma (signo +1) o resta (−1) el monto al saldo de la cuenta, si el ingreso afecta el saldo. */
    private static void efectoEnSaldo(Ingreso i, int signo) {
        if (i.isAfectaSaldo()) {
            Cuenta c = i.getCuenta();
            c.setSaldo(signo > 0 ? c.getSaldo().add(i.getMonto()) : c.getSaldo().subtract(i.getMonto()));
        }
    }

    /**
     * Reglas de negocio. Al editar ({@code actual} no null) se permite conservar una categoría
     * o cuenta que se haya desactivado después, pero no elegir una inactiva nueva.
     */
    private void validar(SolicitudIngreso s, Categoria categoria, Cuenta cuenta, Ingreso actual) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (categoria.getTipo() != TipoCategoria.INGRESO) {
            errores.put("categoriaId", "debe ser una categoría de ingresos");
        } else if (!categoria.isActiva() && (actual == null || !Objects.equals(actual.getCategoria().getId(), categoria.getId()))) {
            errores.put("categoriaId", "la categoría está inactiva");
        }
        if (!CUENTAS_DESTINO.contains(cuenta.getTipo())) {
            errores.put("cuentaId", "un ingreso solo puede llegar a ahorros, fiducuenta o broker");
        } else if (!cuenta.isActiva() && (actual == null || !Objects.equals(actual.getCuenta().getId(), cuenta.getId()))) {
            errores.put("cuentaId", "la cuenta está inactiva");
        }
        if (s.fecha().isAfter(LocalDate.now(reloj))) {
            errores.put("fecha", "no puede ser una fecha futura");
        }
        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
    }

    private Ingreso buscarPropio(Long id) {
        return repositorio.findByIdAndUsuarioId(id, usuarioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Ingreso no encontrado"));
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

    private static BigDecimal suma(List<Ingreso> lista) {
        return lista.stream().map(Ingreso::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
