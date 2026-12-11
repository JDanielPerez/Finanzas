package com.GestionDinero.finanzas.usuarios;

public record UsuarioRespuesta(Long id, String email, String nombre, Rol rol) {

    public static UsuarioRespuesta de(Usuario u) {
        return new UsuarioRespuesta(u.getId(), u.getEmail(), u.getNombre(), u.getRol());
    }
}
