package com.GestionDinero.finanzas.categorias;

import com.GestionDinero.finanzas.comun.seguridad.UsuarioActual;
import com.GestionDinero.finanzas.comun.web.ConflictoException;
import com.GestionDinero.finanzas.comun.web.RecursoNoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ServicioCategorias {

    private final CategoriaRepositorio repositorio;
    private final UsuarioActual usuarioActual;

    @Transactional(readOnly = true)
    public List<CategoriaRespuesta> listar(TipoCategoria tipo) {
        Long usuarioId = usuarioActual.id();
        List<Categoria> categorias = tipo == null
                ? repositorio.findAllByUsuarioIdOrderByTipoAscNombreAsc(usuarioId)
                : repositorio.findAllByUsuarioIdAndTipoOrderByNombreAsc(usuarioId, tipo);
        return categorias.stream().map(CategoriaRespuesta::de).toList();
    }

    @Transactional(readOnly = true)
    public CategoriaRespuesta obtener(Long id) {
        return CategoriaRespuesta.de(buscarPropia(id));
    }

    @Transactional
    public CategoriaRespuesta crear(SolicitudCategoria solicitud) {
        Long usuarioId = usuarioActual.id();
        String nombre = solicitud.nombre().trim();
        validarNombreLibre(usuarioId, solicitud.tipo(), nombre);
        Categoria categoria = new Categoria();
        categoria.setUsuarioId(usuarioId);
        categoria.setNombre(nombre);
        categoria.setTipo(solicitud.tipo());
        categoria.setActiva(solicitud.activa() == null || solicitud.activa());
        return CategoriaRespuesta.de(repositorio.save(categoria));
    }

    @Transactional
    public CategoriaRespuesta actualizar(Long id, SolicitudCategoria solicitud) {
        Categoria categoria = buscarPropia(id);
        String nombre = solicitud.nombre().trim();
        boolean cambiaClave = !categoria.getNombre().equalsIgnoreCase(nombre) || categoria.getTipo() != solicitud.tipo();
        if (cambiaClave) {
            validarNombreLibre(categoria.getUsuarioId(), solicitud.tipo(), nombre);
        }
        categoria.setNombre(nombre);
        categoria.setTipo(solicitud.tipo());
        if (solicitud.activa() != null) {
            categoria.setActiva(solicitud.activa());
        }
        return CategoriaRespuesta.de(categoria);
    }

    /** Con flush para que, si tiene ingresos o gastos asociados, el error de la FK salga aquí y se responda 409. */
    @Transactional
    public void eliminar(Long id) {
        repositorio.delete(buscarPropia(id));
        repositorio.flush();
    }

    private Categoria buscarPropia(Long id) {
        return repositorio.findByIdAndUsuarioId(id, usuarioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Categoría no encontrada"));
    }

    private void validarNombreLibre(Long usuarioId, TipoCategoria tipo, String nombre) {
        if (repositorio.existsByUsuarioIdAndTipoAndNombreIgnoreCase(usuarioId, tipo, nombre)) {
            throw new ConflictoException("Ya tienes una categoría con ese nombre");
        }
    }
}
