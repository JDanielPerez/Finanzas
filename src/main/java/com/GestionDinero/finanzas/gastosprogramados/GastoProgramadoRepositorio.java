package com.GestionDinero.finanzas.gastosprogramados;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Todas las consultas reciben el usuarioId: nunca se lee un gasto programado ajeno. */
public interface GastoProgramadoRepositorio extends JpaRepository<GastoProgramado, Long> {

    Optional<GastoProgramado> findByIdAndUsuarioId(Long id, Long usuarioId);

    @Query("""
            select g from GastoProgramado g
              join fetch g.categoria
              join fetch g.cuenta
            where g.usuarioId = :usuarioId
            """)
    List<GastoProgramado> todos(@Param("usuarioId") Long usuarioId);

    /** Activos con pago pendiente hasta {@code hasta} (incluye los vencidos), del más próximo al más lejano. */
    @Query("""
            select g from GastoProgramado g
              join fetch g.categoria
              join fetch g.cuenta
            where g.usuarioId = :usuarioId
              and g.activo = true
              and g.proximaFecha is not null
              and g.proximaFecha <= :hasta
            order by g.proximaFecha, g.nombre
            """)
    List<GastoProgramado> pendientesHasta(@Param("usuarioId") Long usuarioId, @Param("hasta") LocalDate hasta);
}
