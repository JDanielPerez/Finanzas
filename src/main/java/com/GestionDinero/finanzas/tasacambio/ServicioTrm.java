package com.GestionDinero.finanzas.tasacambio;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * TRM del día. Consulta datos.gov.co como máximo una vez por hora; guarda cada valor
 * obtenido y, si la consulta falla, usa la última TRM guardada.
 */
@Service
@RequiredArgsConstructor
public class ServicioTrm {

    private static final Duration ESPERA_ENTRE_CONSULTAS = Duration.ofHours(1);

    private final ClienteTrm cliente;
    private final TasaCambioRepositorio repositorio;
    private final Clock reloj;

    private volatile Instant ultimaConsulta = Instant.EPOCH;
    private volatile LocalDate diaConsultado;

    /** Transacción propia: se llama desde consultas de solo lectura y aquí puede guardar. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<Trm> actual() {
        LocalDate hoy = LocalDate.now(reloj);
        Instant ahora = reloj.instant();
        boolean tocaConsultar = !hoy.equals(diaConsultado)
                || Duration.between(ultimaConsulta, ahora).compareTo(ESPERA_ENTRE_CONSULTAS) >= 0;
        if (tocaConsultar) {
            ultimaConsulta = ahora;
            diaConsultado = hoy;
            cliente.consultar(hoy).ifPresent(this::guardar);
        }
        return repositorio.findFirstByVigenciaDesdeLessThanEqualOrderByVigenciaDesdeDesc(hoy)
                .map(t -> new Trm(t.getValor(), t.getVigenciaDesde()));
    }

    private void guardar(Trm trm) {
        TasaCambio t = repositorio.findById(trm.fecha()).orElseGet(TasaCambio::new);
        t.setVigenciaDesde(trm.fecha());
        t.setValor(trm.valor().setScale(2, RoundingMode.HALF_UP));
        t.setObtenidaEn(reloj.instant());
        repositorio.save(t);
    }
}
