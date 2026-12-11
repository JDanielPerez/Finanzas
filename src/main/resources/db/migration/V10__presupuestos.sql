-- Presupuestos mensuales: cuánto se piensa gastar en una categoría de gastos en un mes.
--
-- mes: el primer día del mes (2026-12-01 = diciembre de 2026); el servicio lo normaliza.
-- moneda: la del presupuesto. Lo gastado se calcula con los gastos de la categoría en ese mes;
--   los gastos en la otra moneda (COP/USD) se convierten con la TRM del día.
--
-- Solo cuentan los gastos (incluidos los pagos de gastos programados y de deudas, que son gastos).
-- Las transferencias no son gastos y no afectan presupuestos.
--
-- Un presupuesto por categoría y mes. Si se borra la categoría, se borran sus presupuestos
-- (una categoría con gastos no se puede borrar, así que solo pasa con categorías sin uso).
CREATE TABLE presupuestos (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id     BIGINT        NOT NULL,
    categoria_id   BIGINT        NOT NULL,
    mes            DATE          NOT NULL,
    monto          DECIMAL(19,2) NOT NULL,
    moneda         CHAR(3)       NOT NULL,
    creado_en      TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_presupuestos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_presupuestos_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id) ON DELETE CASCADE,
    CONSTRAINT ck_presupuestos_monto CHECK (monto > 0),
    CONSTRAINT uq_presupuestos_categoria_mes UNIQUE (usuario_id, categoria_id, mes)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
