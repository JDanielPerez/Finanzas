-- Gastos programados (periódicos): arriendo, servicios, suscripciones, cuotas...
-- Son una plantilla con la próxima fecha de pago. No mueven dinero por sí solos:
-- al "registrar el pago" se crea un gasto normal (tabla gastos) con su efecto en
-- la cuenta y la próxima fecha avanza un periodo.
--
-- frecuencia: SEMANAL, MENSUAL, BIMESTRAL, TRIMESTRAL, SEMESTRAL o ANUAL.
-- dia_pago: día del mes de referencia (1-31), tomado de la próxima fecha que digita
--   el usuario. Sirve para no perder el día al pasar por meses cortos: un pago el
--   31 cae el 28/29 de febrero y vuelve al 31 en marzo.
-- proxima_fecha: NULL cuando ya no quedan pagos (se pasó de fecha_fin).
-- monto_estimado: TRUE si el valor cambia cada vez (p. ej. servicios públicos);
--   al registrar el pago se digita el valor real.
-- moneda: la del pago; igual que en gastos, una tarjeta en pesos acepta también USD.
CREATE TABLE gastos_programados (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id     BIGINT        NOT NULL,
    nombre         VARCHAR(80)   NOT NULL,
    monto          DECIMAL(19,2) NOT NULL,
    moneda         CHAR(3)       NOT NULL,
    monto_estimado BOOLEAN       NOT NULL DEFAULT FALSE,
    categoria_id   BIGINT        NOT NULL,
    cuenta_id      BIGINT        NOT NULL,
    frecuencia     VARCHAR(20)   NOT NULL,
    dia_pago       TINYINT       NOT NULL,
    proxima_fecha  DATE          NULL,
    fecha_fin      DATE          NULL,
    activo         BOOLEAN       NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_gprog_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_gprog_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id) ON DELETE RESTRICT,
    CONSTRAINT fk_gprog_cuenta FOREIGN KEY (cuenta_id) REFERENCES cuentas (id) ON DELETE RESTRICT,
    CONSTRAINT ck_gprog_monto CHECK (monto > 0),
    CONSTRAINT ck_gprog_dia CHECK (dia_pago BETWEEN 1 AND 31),
    INDEX ix_gprog_usuario_proxima (usuario_id, proxima_fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Cada gasto creado con "registrar pago" queda enlazado a su gasto programado
-- (historial de pagos). Si se borra el programado, los gastos se conservan.
ALTER TABLE gastos
    ADD COLUMN gasto_programado_id BIGINT NULL AFTER cuenta_id,
    ADD CONSTRAINT fk_gastos_programado FOREIGN KEY (gasto_programado_id)
        REFERENCES gastos_programados (id) ON DELETE SET NULL;
