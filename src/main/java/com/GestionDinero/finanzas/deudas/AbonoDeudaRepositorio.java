package com.GestionDinero.finanzas.deudas;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AbonoDeudaRepositorio extends JpaRepository<AbonoDeuda, Long> {

    /** Pagos de una deuda, del más reciente al más antiguo (por orden de registro). */
    @Query("""
            select a from AbonoDeuda a
            where a.usuarioId = :usuarioId and a.deuda.id = :deudaId
            order by a.fecha desc, a.id desc
            """)
    List<AbonoDeuda> deDeuda(@Param("usuarioId") Long usuarioId, @Param("deudaId") Long deudaId);

    Optional<AbonoDeuda> findFirstByUsuarioIdAndDeudaIdOrderByIdDesc(Long usuarioId, Long deudaId);

    Optional<AbonoDeuda> findByIdAndUsuarioIdAndDeudaId(Long id, Long usuarioId, Long deudaId);

    Optional<AbonoDeuda> findByUsuarioIdAndTransferenciaId(Long usuarioId, Long transferenciaId);

    /** Total pagado por deuda: filas [deudaId, suma de montos]. */
    @Query("""
            select a.deuda.id, sum(a.monto) from AbonoDeuda a
            where a.usuarioId = :usuarioId
            group by a.deuda.id
            """)
    List<Object[]> totalPagadoPorDeuda(@Param("usuarioId") Long usuarioId);

    @Query("select coalesce(sum(a.monto), 0) from AbonoDeuda a where a.usuarioId = :usuarioId and a.deuda.id = :deudaId")
    BigDecimal totalPagado(@Param("usuarioId") Long usuarioId, @Param("deudaId") Long deudaId);
}
