package com.GestionDinero.finanzas.cuentas;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Todas las consultas reciben el usuarioId: nunca se lee una cuenta ajena. */
public interface CuentaRepositorio extends JpaRepository<Cuenta, Long> {

    List<Cuenta> findAllByUsuarioIdOrderByTipoAscNombreAsc(Long usuarioId);

    List<Cuenta> findAllByUsuarioIdAndTipoOrderByNombreAsc(Long usuarioId, TipoCuenta tipo);

    List<Cuenta> findAllByUsuarioIdAndActivaTrue(Long usuarioId);

    Optional<Cuenta> findByIdAndUsuarioId(Long id, Long usuarioId);

    boolean existsByUsuarioIdAndNombreIgnoreCase(Long usuarioId, String nombre);
}
