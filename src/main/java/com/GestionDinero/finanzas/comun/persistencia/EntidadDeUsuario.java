package com.GestionDinero.finanzas.comun.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

/**
 * Base de toda entidad que pertenece a un usuario.
 *
 * <p>Regla del proyecto: cada tabla de datos del usuario tiene {@code usuario_id}
 * y los repositorios siempre filtran por él, tomando el id del usuario
 * autenticado ({@link com.GestionDinero.finanzas.comun.seguridad.UsuarioActual}),
 * nunca de lo que mande el cliente.</p>
 */
@Getter
@Setter
@MappedSuperclass
public abstract class EntidadDeUsuario extends EntidadAuditable {

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private Long usuarioId;
}
