package com.GestionDinero.finanzas.gastos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Todas las consultas reciben el usuarioId: nunca se lee un gasto ajeno. */
public interface GastoRepositorio extends JpaRepository<Gasto, Long> {

    Optional<Gasto> findByIdAndUsuarioId(Long id, Long usuarioId);

    /** Pagos registrados de un gasto programado, del más reciente al más antiguo. */
    @Query("""
            select g from Gasto g
              join fetch g.categoria
              join fetch g.cuenta
            where g.usuarioId = :usuarioId and g.gastoProgramadoId = :programadoId
            order by g.fecha desc, g.id desc
            """)
    List<Gasto> pagosDeProgramado(@Param("usuarioId") Long usuarioId, @Param("programadoId") Long programadoId);

    /** Filtros opcionales: un parámetro en null no filtra. */
    @Query("""
            select g from Gasto g
              join fetch g.categoria
              join fetch g.cuenta
            where g.usuarioId = :usuarioId
              and (:desde is null or g.fecha >= :desde)
              and (:hasta is null or g.fecha <= :hasta)
              and (:categoriaId is null or g.categoria.id = :categoriaId)
              and (:cuentaId is null or g.cuenta.id = :cuentaId)
            order by g.fecha desc, g.id desc
            """)
    List<Gasto> buscar(@Param("usuarioId") Long usuarioId,
                       @Param("desde") LocalDate desde,
                       @Param("hasta") LocalDate hasta,
                       @Param("categoriaId") Long categoriaId,
                       @Param("cuentaId") Long cuentaId);
}
