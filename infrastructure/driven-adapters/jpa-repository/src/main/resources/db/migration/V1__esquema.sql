-- Saldos materializados en cuenta: la ruta critica nunca hace SUM sobre movimiento (incidente 30-oct).
CREATE TABLE cuenta (
    numero           VARCHAR(20)  PRIMARY KEY,
    titular          VARCHAR(120) NOT NULL,
    documento        VARCHAR(30)  NOT NULL,
    tipo             VARCHAR(10)  NOT NULL CHECK (tipo IN ('AHORROS', 'CORRIENTE')),
    estado           VARCHAR(10)  NOT NULL CHECK (estado IN ('ACTIVA', 'BLOQUEADA')),
    exenta_gmf       BOOLEAN      NOT NULL,
    apertura         DATE         NOT NULL,
    saldo_contable   BIGINT       NOT NULL,
    saldo_disponible BIGINT       NOT NULL,
    CONSTRAINT ck_cuenta_disponible_no_negativo CHECK (saldo_disponible >= 0),
    CONSTRAINT ck_cuenta_disponible_le_contable CHECK (saldo_disponible <= saldo_contable)
);

CREATE INDEX ix_cuenta_documento ON cuenta (documento);

CREATE TABLE transferencia (
    id                      UUID         PRIMARY KEY,
    idempotency_key         UUID         NOT NULL,
    hash_solicitud          VARCHAR(64)  NOT NULL,
    cuenta_origen           VARCHAR(20)  NOT NULL REFERENCES cuenta (numero),
    entidad_destino         VARCHAR(4)   NOT NULL CHECK (entidad_destino IN ('0007', '0013', '0023', '0051')),
    cuenta_destino          VARCHAR(20)  NOT NULL,
    tipo_cuenta_destino     VARCHAR(10)  NOT NULL CHECK (tipo_cuenta_destino IN ('AHORROS', 'CORRIENTE')),
    documento_beneficiario  VARCHAR(30)  NOT NULL,
    nombre_beneficiario     VARCHAR(120) NOT NULL,
    valor                   BIGINT       NOT NULL CHECK (valor > 0 AND valor <= 20000000),
    gmf                     BIGINT       NOT NULL CHECK (gmf >= 0),
    estado                  VARCHAR(10)  NOT NULL CHECK (estado IN ('PENDIENTE', 'EXITOSA', 'RECHAZADA')),
    motivo_rechazo          VARCHAR(40),
    referencia_rci          VARCHAR(16)  NOT NULL,
    fecha_creacion          TIMESTAMPTZ  NOT NULL,
    fecha_actualizacion     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_transferencia_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT uq_transferencia_referencia_rci UNIQUE (referencia_rci),
    CONSTRAINT ck_transferencia_motivo CHECK ((estado = 'RECHAZADA') = (motivo_rechazo IS NOT NULL))
);

CREATE INDEX ix_transferencia_cuenta_fecha ON transferencia (cuenta_origen, fecha_creacion DESC);
-- Conciliacion: solo interesan las pendientes.
CREATE INDEX ix_transferencia_pendientes ON transferencia (fecha_creacion) WHERE estado = 'PENDIENTE';

CREATE TABLE movimiento (
    id               UUID        PRIMARY KEY,
    cuenta           VARCHAR(20) NOT NULL REFERENCES cuenta (numero),
    fecha            TIMESTAMPTZ NOT NULL,
    concepto         VARCHAR(20) NOT NULL
        CHECK (concepto IN ('SALDO_MIGRADO', 'TRANSFERENCIA', 'RETIRO', 'GMF', 'CONSIGNACION', 'CHEQUE')),
    tipo             VARCHAR(10) NOT NULL CHECK (tipo IN ('CREDITO', 'DEBITO')),
    valor            BIGINT      NOT NULL CHECK (valor > 0),
    estado           VARCHAR(10) NOT NULL CHECK (estado IN ('APLICADO', 'EN_CANJE', 'REVERSADO')),
    transferencia_id UUID REFERENCES transferencia (id)
);

-- Extracto paginado y consultas por cuenta con orden estable.
CREATE INDEX ix_movimiento_cuenta_fecha ON movimiento (cuenta, fecha DESC, id);
-- Acumulado mensual del GMF: indice parcial acotado a los debitos gravables vigentes.
CREATE INDEX ix_movimiento_gmf_acumulado ON movimiento (cuenta, fecha)
    WHERE tipo = 'DEBITO' AND concepto IN ('TRANSFERENCIA', 'RETIRO') AND estado = 'APLICADO';
CREATE INDEX ix_movimiento_transferencia ON movimiento (transferencia_id) WHERE transferencia_id IS NOT NULL;

-- Traza de auditoria de cada transferencia y cada cambio de estado.
CREATE TABLE transferencia_auditoria (
    id               BIGSERIAL   PRIMARY KEY,
    transferencia_id UUID        NOT NULL REFERENCES transferencia (id),
    estado_anterior  VARCHAR(10),
    estado_nuevo     VARCHAR(10) NOT NULL,
    motivo           VARCHAR(40),
    actor            VARCHAR(60) NOT NULL,
    fecha            TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_auditoria_transferencia ON transferencia_auditoria (transferencia_id, id);
