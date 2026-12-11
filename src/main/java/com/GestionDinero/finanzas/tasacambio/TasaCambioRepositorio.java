package com.GestionDinero.finanzas.tasacambio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface TasaCambioRepositorio extends JpaRepository<TasaCambio, LocalDate> {

    Optional<TasaCambio> findFirstByVigenciaDesdeLessThanEqualOrderByVigenciaDesdeDesc(LocalDate fecha);
}
