-- Transferencias: dinero que se mueve entre productos del mismo usuario (ahorros → fiducuenta,
-- pago de la tarjeta, fondear el broker, abrir un CDT, pagar la cuota de un préstamo...).
-- No son ingresos ni gastos: no cuentan en reportes ni presupuestos, solo mueven saldos.
--
-- Origen: siempre una cuenta. monto está en moneda (la de la cuenta origen) y se resta de su
--   saldo (si el origen es una tarjeta de crédito, p. ej. un avance, suma a su deuda).
-- Destino: una cuenta (cuenta_destino_id) o una deuda del módulo deudas (deuda_id), nunca las dos
--   (lo valida el servicio: MariaDB no permite un CHECK sobre deuda_id porque su FK es ON DELETE SET NULL).
--   monto_destino está en moneda_destino y se suma al saldo de la cuenta destino; si es una
--   tarjeta de crédito baja su deuda en esa moneda (COP en saldo, USD en deuda_usd); si es una
--   deuda se registra como pago (abono) de la deuda.
--   Si las monedas son iguales, monto_destino = monto. Si no, trm guarda los pesos por dólar
--   (monto en pesos / monto en dólares) cuando el par es COP/USD.
-- tipo_abono: solo con deuda (CUOTA o ABONO_CAPITAL, como en abonos_deuda).
--
-- Las FK a cuentas son RESTRICT: no se puede borrar una cuenta con transferencias (se puede
-- desactivar). Si se borra la deuda destino, la transferencia se conserva (el dinero sí salió
-- de la cuenta) con deuda_id en NULL.
CREATE TABLE transferencias (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id        BIGINT        NOT NULL,
    fecha             DATE          NOT NULL,
    cuenta_origen_id  BIGINT        NOT NULL,
    monto             DECIMAL(19,2) NOT NULL,
    moneda            CHAR(3)       NOT NULL,
    cuenta_destino_id BIGINT        NULL,
    deuda_id          BIGINT        NULL,
    moneda_destino    CHAR(3)       NOT NULL,
    monto_destino     DECIMAL(19,2) NOT NULL,
    trm               DECIMAL(19,2) NULL,
    tipo_abono        VARCHAR(20)   NULL,
    descripcion       VARCHAR(160)  NULL,
    creado_en         TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en    TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_transferencias_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_transferencias_origen FOREIGN KEY (cuenta_origen_id) REFERENCES cuentas (id) ON DELETE RESTRICT,
    CONSTRAINT fk_transferencias_destino FOREIGN KEY (cuenta_destino_id) REFERENCES cuentas (id) ON DELETE RESTRICT,
    CONSTRAINT fk_transferencias_deuda FOREIGN KEY (deuda_id) REFERENCES deudas (id) ON DELETE SET NULL,
    CONSTRAINT ck_transferencias_monto CHECK (monto > 0 AND monto_destino > 0),
    CONSTRAINT ck_transferencias_tipo_abono CHECK (tipo_abono IS NULL OR tipo_abono IN ('CUOTA', 'ABONO_CAPITAL')),
    INDEX ix_transferencias_usuario_fecha (usuario_id, fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- El pago de deuda que creó una transferencia. Ese pago no se deshace desde Deudas sino
-- editando o eliminando la transferencia (que además devuelve el dinero a la cuenta origen).
ALTER TABLE abonos_deuda
    ADD COLUMN transferencia_id BIGINT NULL AFTER gasto_id,
    ADD CONSTRAINT fk_abonos_transferencia FOREIGN KEY (transferencia_id) REFERENCES transferencias (id) ON DELETE SET NULL;
