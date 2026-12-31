CREATE TABLE maintenance_plans (
    id              UUID PRIMARY KEY,
    organization_id UUID           NOT NULL,
    machine_id      UUID           NOT NULL,
    name            VARCHAR(120)   NOT NULL,
    interval_hours  INTEGER CHECK (interval_hours > 0),
    interval_days   INTEGER CHECK (interval_days > 0),
    -- Desde dónde se cuenta hasta que haya un servicio registrado.
    start_date      DATE           NOT NULL,
    start_hours     NUMERIC(10, 1) NOT NULL CHECK (start_hours >= 0),
    active          BOOLEAN        NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL,
    updated_at      TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uk_maintenance_plans_id_organization UNIQUE (id, organization_id),
    CONSTRAINT uk_maintenance_plans_id_machine UNIQUE (id, machine_id, organization_id),
    CONSTRAINT ck_maintenance_plans_interval CHECK (interval_hours IS NOT NULL OR interval_days IS NOT NULL),
    CONSTRAINT fk_maintenance_plans_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id)
);

CREATE INDEX ix_maintenance_plans_organization ON maintenance_plans (organization_id);
CREATE INDEX ix_maintenance_plans_machine ON maintenance_plans (machine_id);

CREATE TABLE maintenance_records (
    id              UUID PRIMARY KEY,
    organization_id UUID           NOT NULL,
    machine_id      UUID           NOT NULL,
    -- Es NULL en los servicios correctivos.
    plan_id         UUID,
    description     VARCHAR(200)   NOT NULL,
    service_date    DATE           NOT NULL,
    engine_hours    NUMERIC(10, 1) NOT NULL CHECK (engine_hours >= 0),
    parts           VARCHAR(500),
    cost            NUMERIC(14, 2) CHECK (cost >= 0),
    currency        VARCHAR(3),
    created_by      UUID,
    created_at      TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_maintenance_records_currency CHECK (currency IN ('ARS', 'USD')),
    CONSTRAINT ck_maintenance_records_cost CHECK ((cost IS NULL) = (currency IS NULL)),
    CONSTRAINT fk_maintenance_records_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id),
    -- Incluye la máquina: un servicio no puede reiniciar el plan de otra.
    CONSTRAINT fk_maintenance_records_plan
        FOREIGN KEY (plan_id, machine_id, organization_id)
            REFERENCES maintenance_plans (id, machine_id, organization_id),
    CONSTRAINT fk_maintenance_records_created_by
        FOREIGN KEY (created_by, organization_id) REFERENCES users (id, organization_id)
);

CREATE INDEX ix_maintenance_records_organization ON maintenance_records (organization_id, service_date DESC);
CREATE INDEX ix_maintenance_records_machine ON maintenance_records (machine_id, service_date DESC);
CREATE INDEX ix_maintenance_records_plan ON maintenance_records (plan_id, service_date DESC, created_at DESC);

ALTER TABLE machine_status
    ADD COLUMN engine_hours             DOUBLE PRECISION,
    ADD COLUMN engine_hours_measured_at TIMESTAMPTZ;

UPDATE machine_status s SET engine_hours = e.engine_hours, engine_hours_measured_at = e.measured_at
FROM (
    SELECT DISTINCT ON (machine_id) machine_id, engine_hours, measured_at
    FROM telemetry_events
    WHERE engine_hours IS NOT NULL
    ORDER BY machine_id, measured_at DESC
) e
WHERE e.machine_id = s.machine_id;

ALTER TABLE alerts
    ADD COLUMN maintenance_plan_id UUID,
    DROP CONSTRAINT ck_alerts_type,
    ADD CONSTRAINT ck_alerts_type CHECK (type IN
        ('TEMPERATURA_MOTOR', 'COMBUSTIBLE_BAJO', 'PRESION_ACEITE', 'TENSION_BATERIA', 'SIN_COMUNICACION',
         'MANTENIMIENTO')),
    ADD CONSTRAINT ck_alerts_maintenance_plan CHECK ((type = 'MANTENIMIENTO') = (maintenance_plan_id IS NOT NULL)),
    ADD CONSTRAINT fk_alerts_maintenance_plan
        FOREIGN KEY (maintenance_plan_id, machine_id, organization_id)
            REFERENCES maintenance_plans (id, machine_id, organization_id);

-- En mantenimiento la unicidad es por plan: un servicio vencido no puede ocultar a otro.
DROP INDEX uk_alerts_active;
CREATE UNIQUE INDEX uk_alerts_active ON alerts (machine_id, type)
    WHERE status = 'ACTIVA' AND maintenance_plan_id IS NULL;
CREATE UNIQUE INDEX uk_alerts_active_plan ON alerts (maintenance_plan_id)
    WHERE status = 'ACTIVA' AND maintenance_plan_id IS NOT NULL;
