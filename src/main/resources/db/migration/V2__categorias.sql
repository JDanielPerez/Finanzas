-- Categorías de ingresos y gastos, propias de cada usuario.
-- Es la primera tabla de dominio y sirve de plantilla para las siguientes:
-- usuario_id obligatorio, FK a usuarios e índice que empieza por usuario_id.
CREATE TABLE categorias (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    usuario_id     BIGINT       NOT NULL,
    nombre         VARCHAR(80)  NOT NULL,
    tipo           VARCHAR(20)  NOT NULL,
    activa         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_categorias_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT uk_categorias_usuario_tipo_nombre UNIQUE (usuario_id, tipo, nombre),
    CONSTRAINT ck_categorias_tipo CHECK (tipo IN ('INGRESO', 'GASTO'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
