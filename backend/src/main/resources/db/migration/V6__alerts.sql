-- Solo guarda los cambios sobre las reglas iniciales, que están en el código.
-- Sin machine_id vale para toda la organización.
CREATE TABLE alert_rules (
    organization_id      UUID        NOT NULL REFERENCES organizations (id),
    machine_id           UUID,
    type                 VARCHAR(30) NOT NULL,
    threshold            NUMERIC(8, 2),
    min_duration_seconds INTEGER CHECK (min_duration_seconds >= 0),
    severity             VARCHAR(20) NOT NULL,
    enabled              BOOLEAN     NOT NULL,
    updated_at           TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_alert_rules_scope UNIQUE NULLS NOT DISTINCT (organization_id, type, machine_id),
    CONSTRAINT ck_alert_rules_type CHECK (type IN
        ('TEMPERATURA_MOTOR', 'COMBUSTIBLE_BAJO', 'PRESION_ACEITE', 'TENSION_BATERIA', 'SIN_COMUNICACION')),
    CONSTRAINT ck_alert_rules_severity CHECK (severity IN ('ADVERTENCIA', 'CRITICA')),
    CONSTRAINT fk_alert_rules_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id)
);

-- Desde cuándo cada variable está fuera de rango o normal, para exigir una duración mínima.
CREATE TABLE alert_conditions (
    machine_id       UUID        NOT NULL,
    type             VARCHAR(30) NOT NULL,
    organization_id  UUID        NOT NULL,
    breached         BOOLEAN     NOT NULL,
    since            TIMESTAMPTZ NOT NULL,
    last_measured_at TIMESTAMPTZ NOT NULL,
    extreme_value    NUMERIC     NOT NULL,
    PRIMARY KEY (machine_id, type),
    CONSTRAINT fk_alert_conditions_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id)
);

CREATE TABLE alerts (
    id               UUID PRIMARY KEY,
    organization_id  UUID        NOT NULL,
    machine_id       UUID        NOT NULL,
    type             VARCHAR(30) NOT NULL,
    severity         VARCHAR(20) NOT NULL,
    status           VARCHAR(20) NOT NULL,
    threshold        NUMERIC(8, 2),
    extreme_value    NUMERIC,
    started_at       TIMESTAMPTZ NOT NULL,
    last_detected_at TIMESTAMPTZ NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    resolved_at      TIMESTAMPTZ,
    -- Es NULL cuando se resolvió sola.
    resolved_by      UUID,
    CONSTRAINT ck_alerts_type CHECK (type IN
        ('TEMPERATURA_MOTOR', 'COMBUSTIBLE_BAJO', 'PRESION_ACEITE', 'TENSION_BATERIA', 'SIN_COMUNICACION')),
    CONSTRAINT ck_alerts_severity CHECK (severity IN ('ADVERTENCIA', 'CRITICA')),
    CONSTRAINT ck_alerts_status CHECK (status IN ('ACTIVA', 'RESUELTA')),
    CONSTRAINT ck_alerts_resolution CHECK ((status = 'RESUELTA') = (resolved_at IS NOT NULL)),
    CONSTRAINT fk_alerts_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id),
    CONSTRAINT fk_alerts_resolved_by
        FOREIGN KEY (resolved_by, organization_id) REFERENCES users (id, organization_id)
);

-- Impide alertas repetidas aunque dos procesos evalúen la misma máquina a la vez.
CREATE UNIQUE INDEX uk_alerts_active ON alerts (machine_id, type) WHERE status = 'ACTIVA';
CREATE INDEX ix_alerts_organization ON alerts (organization_id, started_at DESC);
CREATE INDEX ix_alerts_machine ON alerts (machine_id, started_at DESC);
