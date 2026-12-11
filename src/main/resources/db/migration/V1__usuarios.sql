-- Usuarios de la aplicación.
-- Toda tabla con datos del usuario lleva usuario_id con FK a esta tabla
-- (esquema único multiusuario, filtrado por el usuario autenticado).
CREATE TABLE usuarios (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    email          VARCHAR(160) NOT NULL,
    nombre         VARCHAR(120) NOT NULL,
    clave_hash     VARCHAR(255) NOT NULL,
    rol            VARCHAR(20)  NOT NULL DEFAULT 'USUARIO',
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_usuarios_email UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
