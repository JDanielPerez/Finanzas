-- Gastos casuales (los gastos programados/periódicos van en otro módulo):
-- cuánto salió, cuándo, en qué categoría (tipo GASTO) y con qué cuenta se pagó.
--
-- moneda: la del gasto. En cuentas de ahorros y fiducuentas es la de la cuenta.
-- En una tarjeta de crédito en pesos puede ser COP o USD: el gasto en COP aumenta
-- la deuda en pesos (cuentas.saldo) y el gasto en USD la deuda en dólares
-- (cuentas.deuda_usd).
--
-- afecta_saldo: si es TRUE, el gasto se aplicó a la cuenta al crearlo (resta del
-- saldo, o suma a la deuda de la tarjeta) y se revierte si se edita o elimina.
-- FALSE sirve para cargar gastos pasados que ya están en el saldo digitado a mano.
--
-- Las FK a categorías y cuentas son RESTRICT: no se puede borrar una categoría
-- o cuenta que tenga gastos (se puede desactivar).
CREATE TABLE gastos (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id     BIGINT        NOT NULL,
    fecha          DATE          NOT NULL,
    monto          DECIMAL(19,2) NOT NULL,
    moneda         CHAR(3)       NOT NULL,
    descripcion    VARCHAR(160)  NULL,
    categoria_id   BIGINT        NOT NULL,
    cuenta_id      BIGINT        NOT NULL,
    afecta_saldo   BOOLEAN       NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_gastos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_gastos_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id) ON DELETE RESTRICT,
    CONSTRAINT fk_gastos_cuenta FOREIGN KEY (cuenta_id) REFERENCES cuentas (id) ON DELETE RESTRICT,
    CONSTRAINT ck_gastos_monto CHECK (monto > 0),
    INDEX ix_gastos_usuario_fecha (usuario_id, fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
