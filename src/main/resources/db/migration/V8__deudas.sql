-- Deudas: préstamos y créditos (libre inversión, hipotecario, vehículo, libranza,
-- educativo, personales con terceros...). Las tarjetas de crédito NO van aquí: su
-- deuda ya vive en "cuentas" (saldo en pesos y deuda_usd) y el plan de pago las lee
-- de allá, para no tener el mismo dinero en dos lugares.
--
-- saldo: capital que se debe hoy (lo que falta por pagar, sin intereses futuros).
-- tasa_ea: tasa efectiva anual en porcentaje (24.5 = 24,5 % E.A.); 0 en un préstamo sin intereses.
-- cuota: lo que se paga cada mes, incluidos seguros y otros cargos. NULL = sin cuota fija
--   (p. ej. un préstamo de un familiar que se paga cuando se puede).
-- cargos_mensuales: parte de la cuota que no es capital ni intereses (seguro de vida,
--   seguro del vehículo, cuota de manejo...).
-- proxima_cuota: fecha del próximo pago de cuota. Avanza un mes al registrar una cuota.
--   dia_pago guarda el día de referencia (igual que en gastos programados: 31 → 28 feb → 31 mar).
-- cuenta_id / categoria_id: con qué cuenta y en qué categoría de gastos se registra el pago
--   por defecto (se pueden cambiar en cada pago). Si se borran, quedan en NULL.
CREATE TABLE deudas (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id       BIGINT        NOT NULL,
    tipo             VARCHAR(20)   NOT NULL,
    nombre           VARCHAR(80)   NOT NULL,
    acreedor         VARCHAR(80)   NULL,
    moneda           CHAR(3)       NOT NULL DEFAULT 'COP',
    monto_inicial    DECIMAL(19,2) NULL,
    saldo            DECIMAL(19,2) NOT NULL,
    tasa_ea          DECIMAL(7,2)  NOT NULL DEFAULT 0,
    cuota            DECIMAL(19,2) NULL,
    cargos_mensuales DECIMAL(19,2) NULL,
    dia_pago         TINYINT       NULL,
    proxima_cuota    DATE          NULL,
    fecha_inicio     DATE          NULL,
    plazo_meses      SMALLINT      NULL,
    cuenta_id        BIGINT        NULL,
    categoria_id     BIGINT        NULL,
    notas            VARCHAR(255)  NULL,
    creado_en        TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en   TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_deudas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_deudas_cuenta FOREIGN KEY (cuenta_id) REFERENCES cuentas (id) ON DELETE SET NULL,
    CONSTRAINT fk_deudas_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id) ON DELETE SET NULL,
    CONSTRAINT ck_deudas_tipo CHECK (tipo IN ('LIBRE_INVERSION', 'HIPOTECARIO', 'VEHICULO', 'LIBRANZA',
                                              'EDUCATIVO', 'PERSONAL', 'OTRO')),
    CONSTRAINT ck_deudas_saldo CHECK (saldo >= 0),
    CONSTRAINT ck_deudas_tasa CHECK (tasa_ea >= 0),
    CONSTRAINT ck_deudas_dia CHECK (dia_pago IS NULL OR dia_pago BETWEEN 1 AND 31),
    INDEX ix_deudas_usuario (usuario_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Pagos (abonos) a una deuda. Cada uno separa capital, intereses y cargos: solo el
-- capital baja el saldo. tipo CUOTA avanza la próxima cuota; ABONO_CAPITAL es un pago
-- extra que va todo a capital.
-- saldo_anterior, proxima_cuota_anterior y cuota_anterior permiten deshacer el último
-- pago exactamente (solo se puede deshacer el más reciente).
-- gasto_id: el gasto que se creó en la cuenta con que se pagó (NULL si el pago no se
-- descontó de ninguna cuenta). El gasto no se puede editar ni borrar desde Gastos.
CREATE TABLE abonos_deuda (
    id                     BIGINT        NOT NULL AUTO_INCREMENT,
    usuario_id             BIGINT        NOT NULL,
    deuda_id               BIGINT        NOT NULL,
    fecha                  DATE          NOT NULL,
    tipo                   VARCHAR(20)   NOT NULL,
    monto                  DECIMAL(19,2) NOT NULL,
    capital                DECIMAL(19,2) NOT NULL,
    intereses              DECIMAL(19,2) NOT NULL,
    cargos                 DECIMAL(19,2) NOT NULL,
    saldo_anterior         DECIMAL(19,2) NOT NULL,
    proxima_cuota_anterior DATE          NULL,
    cuota_anterior         DECIMAL(19,2) NULL,
    gasto_id               BIGINT        NULL,
    creado_en              TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en         TIMESTAMP(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_abonos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_abonos_deuda FOREIGN KEY (deuda_id) REFERENCES deudas (id) ON DELETE CASCADE,
    CONSTRAINT fk_abonos_gasto FOREIGN KEY (gasto_id) REFERENCES gastos (id) ON DELETE SET NULL,
    CONSTRAINT ck_abonos_tipo CHECK (tipo IN ('CUOTA', 'ABONO_CAPITAL')),
    CONSTRAINT ck_abonos_monto CHECK (monto > 0),
    INDEX ix_abonos_deuda_fecha (deuda_id, fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Los gastos creados al pagar una deuda quedan marcados con su deuda. Si la deuda se
-- borra, los gastos se conservan como gastos normales.
ALTER TABLE gastos
    ADD COLUMN deuda_id BIGINT NULL AFTER gasto_programado_id,
    ADD CONSTRAINT fk_gastos_deuda FOREIGN KEY (deuda_id) REFERENCES deudas (id) ON DELETE SET NULL;
