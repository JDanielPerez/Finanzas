package com.GestionDinero.finanzas.categorias;

public record CategoriaRespuesta(Long id, String nombre, TipoCategoria tipo, boolean activa) {

    public static CategoriaRespuesta de(Categoria c) {
        return new CategoriaRespuesta(c.getId(), c.getNombre(), c.getTipo(), c.isActiva());
    }
}
