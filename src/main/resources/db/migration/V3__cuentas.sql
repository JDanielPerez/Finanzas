-- Productos financieros del usuario: cuentas de ahorros, tarjetas de crédito,
-- CDT, fiducuentas y cuentas en brokers. Una sola tabla con columna "tipo";
-- las columnas propias de cada tipo son opcionales y las valida el servicio.
--
-- saldo: lo que hay en el producto. En tarjetas de crédito es la deuda actual.
-- tasa_ea: tasa efectiva anual en porcentaje (11.5 = 11,5 % E.A.).
CREATE TABLE cuentas (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id        BIGINT        NOT NULL,
    tipo              VARCHAR(20)   NOT NULL,
    nombre            VARCHAR(80)   NOT NULL,
    entidad           VARCHAR(80)   NULL,
    ultimos_digitos   VARCHAR(4)    NULL,
    moneda            CHAR(3)       NOT NULL DEFAULT 'COP',
    saldo             DECIMAL(19,2) NOT NULL DEFAULT 0,
    tasa_ea           DECIMAL(7,4)  NULL,
    -- Tarjeta de crédito
    cupo              DECIMAL(19,2) NULL,
    dia_corte         TINYINT       NULL,
    dia_pago          TINYINT       NULL,
    -- CDT
    fecha_apertura    DATE          NULL,
    fecha_vencimiento DATE          NULL,
    activa            BOOLEAN       NOT NULL DEFAULT TRUE,
    creado_en         TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en    TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_cuentas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT uk_cuentas_usuario_nombre UNIQUE (usuario_id, nombre),
    CONSTRAINT ck_cuentas_tipo CHECK (tipo IN ('AHORROS', 'TARJETA_CREDITO', 'CDT', 'FIDUCUENTA', 'BROKER')),
    CONSTRAINT ck_cuentas_dia_corte CHECK (dia_corte IS NULL OR dia_corte BETWEEN 1 AND 31),
    CONSTRAINT ck_cuentas_dia_pago CHECK (dia_pago IS NULL OR dia_pago BETWEEN 1 AND 31)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
