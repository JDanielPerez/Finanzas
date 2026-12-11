package com.GestionDinero.finanzas.categorias;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Todas las consultas reciben el usuarioId: nunca se lee una categoría ajena. */
public interface CategoriaRepositorio extends JpaRepository<Categoria, Long> {

    List<Categoria> findAllByUsuarioIdOrderByTipoAscNombreAsc(Long usuarioId);

    List<Categoria> findAllByUsuarioIdAndTipoOrderByNombreAsc(Long usuarioId, TipoCategoria tipo);

    Optional<Categoria> findByIdAndUsuarioId(Long id, Long usuarioId);

    boolean existsByUsuarioIdAndTipoAndNombreIgnoreCase(Long usuarioId, TipoCategoria tipo, String nombre);
}
