package com.GestionDinero.finanzas.ingresos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Todas las consultas reciben el usuarioId: nunca se lee un ingreso ajeno. */
public interface IngresoRepositorio extends JpaRepository<Ingreso, Long> {

    Optional<Ingreso> findByIdAndUsuarioId(Long id, Long usuarioId);

    /** Filtros opcionales: un parámetro en null no filtra. */
    @Query("""
            select i from Ingreso i
              join fetch i.categoria
              join fetch i.cuenta
            where i.usuarioId = :usuarioId
              and (:desde is null or i.fecha >= :desde)
              and (:hasta is null or i.fecha <= :hasta)
              and (:categoriaId is null or i.categoria.id = :categoriaId)
              and (:cuentaId is null or i.cuenta.id = :cuentaId)
            order by i.fecha desc, i.id desc
            """)
    List<Ingreso> buscar(@Param("usuarioId") Long usuarioId,
                         @Param("desde") LocalDate desde,
                         @Param("hasta") LocalDate hasta,
                         @Param("categoriaId") Long categoriaId,
                         @Param("cuentaId") Long cuentaId);
}
