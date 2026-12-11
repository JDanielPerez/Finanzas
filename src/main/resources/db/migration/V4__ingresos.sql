-- Ingresos del usuario: cuánto entró, cuándo, de qué categoría (tipo INGRESO)
-- y a qué cuenta llegó. La moneda es la de la cuenta destino.
--
-- afecta_saldo: si es TRUE, el ingreso se sumó al saldo de la cuenta al crearlo
-- (y se resta si se edita o elimina). FALSE sirve para cargar ingresos pasados
-- que ya están incluidos en el saldo digitado a mano.
--
-- Las FK a categorías y cuentas son RESTRICT: no se puede borrar una categoría
-- o cuenta que tenga ingresos (se puede desactivar).
CREATE TABLE ingresos (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id     BIGINT        NOT NULL,
    fecha          DATE          NOT NULL,
    monto          DECIMAL(19,2) NOT NULL,
    descripcion    VARCHAR(160)  NULL,
    categoria_id   BIGINT        NOT NULL,
    cuenta_id      BIGINT        NOT NULL,
    afecta_saldo   BOOLEAN       NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_ingresos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_ingresos_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ingresos_cuenta FOREIGN KEY (cuenta_id) REFERENCES cuentas (id) ON DELETE RESTRICT,
    CONSTRAINT ck_ingresos_monto CHECK (monto > 0),
    INDEX ix_ingresos_usuario_fecha (usuario_id, fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
