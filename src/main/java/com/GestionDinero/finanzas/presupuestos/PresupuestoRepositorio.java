package com.GestionDinero.finanzas.presupuestos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Todas las consultas reciben el usuarioId: nunca se lee un presupuesto ajeno. */
public interface PresupuestoRepositorio extends JpaRepository<Presupuesto, Long> {

    @Query("""
            select p from Presupuesto p
              join fetch p.categoria
            where p.id = :id and p.usuarioId = :usuarioId
            """)
    Optional<Presupuesto> buscarPropio(@Param("id") Long id, @Param("usuarioId") Long usuarioId);

    /** Presupuestos de un mes ({@code mes} = primer día), por nombre de categoría. */
    @Query("""
            select p from Presupuesto p
              join fetch p.categoria
            where p.usuarioId = :usuarioId and p.mes = :mes
            order by p.categoria.nombre asc
            """)
    List<Presupuesto> delMes(@Param("usuarioId") Long usuarioId, @Param("mes") LocalDate mes);

    boolean existsByUsuarioIdAndCategoriaIdAndMes(Long usuarioId, Long categoriaId, LocalDate mes);
}
