package com.GestionDinero.finanzas.deudas;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Todas las consultas reciben el usuarioId: nunca se lee una deuda ajena. */
public interface DeudaRepositorio extends JpaRepository<Deuda, Long> {

    Optional<Deuda> findByIdAndUsuarioId(Long id, Long usuarioId);

    @Query("""
            select d from Deuda d
              left join fetch d.cuenta
              left join fetch d.categoria
            where d.usuarioId = :usuarioId
            """)
    List<Deuda> todas(@Param("usuarioId") Long usuarioId);
}
