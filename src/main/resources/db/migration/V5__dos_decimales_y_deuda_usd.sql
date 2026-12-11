-- Todos los valores se guardan con 2 decimales (la tasa E.A. también; antes tenía 4).
-- Las tarjetas de crédito pueden tener deuda en pesos y en dólares a la vez:
-- "saldo" es la deuda en la moneda de la tarjeta (COP) y "deuda_usd" la deuda en dólares.
ALTER TABLE cuentas
    MODIFY tasa_ea DECIMAL(7,2) NULL,
    ADD COLUMN deuda_usd DECIMAL(19,2) NULL AFTER saldo;

-- TRM oficial (pesos por dólar) consultada en datos.gov.co. Es un dato de referencia
-- común a todos los usuarios, por eso no lleva usuario_id. Se guarda la última
-- obtenida para usarla si la consulta externa falla.
CREATE TABLE tasas_cambio (
    vigencia_desde DATE          NOT NULL,
    valor          DECIMAL(19,2) NOT NULL,
    obtenida_en    TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (vigencia_desde),
    CONSTRAINT ck_tasas_cambio_valor CHECK (valor > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
