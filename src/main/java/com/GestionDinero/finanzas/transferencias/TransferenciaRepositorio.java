package com.GestionDinero.finanzas.transferencias;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Todas las consultas reciben el usuarioId: nunca se lee una transferencia ajena. */
public interface TransferenciaRepositorio extends JpaRepository<Transferencia, Long> {

    Optional<Transferencia> findByIdAndUsuarioId(Long id, Long usuarioId);

    /** Filtros opcionales: un parámetro en null no filtra. {@code cuentaId} busca en origen o destino. */
    @Query("""
            select t from Transferencia t
              join fetch t.cuentaOrigen o
              left join fetch t.cuentaDestino d
              left join fetch t.deuda
            where t.usuarioId = :usuarioId
              and (:desde is null or t.fecha >= :desde)
              and (:hasta is null or t.fecha <= :hasta)
              and (:cuentaId is null or o.id = :cuentaId or d.id = :cuentaId)
            order by t.fecha desc, t.id desc
            """)
    List<Transferencia> buscar(@Param("usuarioId") Long usuarioId,
                               @Param("desde") LocalDate desde,
                               @Param("hasta") LocalDate hasta,
                               @Param("cuentaId") Long cuentaId);
}
