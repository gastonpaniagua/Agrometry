-- Permite que la orden exija que el lote sea del establecimiento indicado.
ALTER TABLE fields
    ADD CONSTRAINT uk_fields_id_establishment UNIQUE (id, establishment_id, organization_id);

CREATE TABLE work_orders (
    id                   UUID PRIMARY KEY,
    organization_id      UUID        NOT NULL REFERENCES organizations (id),
    task                 VARCHAR(20) NOT NULL,
    crop                 VARCHAR(60),
    establishment_id     UUID        NOT NULL,
    field_id             UUID,
    machine_id           UUID        NOT NULL,
    operator_id          UUID        NOT NULL,
    planned_date         DATE,
    notes                VARCHAR(1000),
    status               VARCHAR(20) NOT NULL,
    finished_at          TIMESTAMPTZ,
    -- Los completa la tarea de avance. Se guarda la superficie del lote para que una orden
    -- ya cerrada no cambie si después se corrige el alambrado.
    target_hectares      NUMERIC(14, 2),
    estimated_hectares   NUMERIC(14, 2),
    progress_updated_at  TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL,
    updated_at           TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_work_orders_id_machine UNIQUE (id, machine_id, organization_id),
    CONSTRAINT ck_work_orders_task CHECK (task IN
        ('SIEMBRA', 'PULVERIZACION', 'COSECHA', 'FERTILIZACION', 'LABRANZA', 'TRANSPORTE')),
    CONSTRAINT ck_work_orders_status CHECK (status IN
        ('PENDIENTE', 'EN_CURSO', 'PAUSADA', 'TERMINADA', 'CANCELADA')),
    CONSTRAINT ck_work_orders_field CHECK (field_id IS NOT NULL OR task = 'TRANSPORTE'),
    CONSTRAINT ck_work_orders_finished CHECK ((status IN ('TERMINADA', 'CANCELADA')) = (finished_at IS NOT NULL)),
    CONSTRAINT fk_work_orders_establishment
        FOREIGN KEY (establishment_id, organization_id) REFERENCES establishments (id, organization_id),
    CONSTRAINT fk_work_orders_field
        FOREIGN KEY (field_id, establishment_id, organization_id)
            REFERENCES fields (id, establishment_id, organization_id),
    CONSTRAINT fk_work_orders_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id),
    CONSTRAINT fk_work_orders_operator
        FOREIGN KEY (operator_id, organization_id) REFERENCES operators (id, organization_id)
);

CREATE INDEX ix_work_orders_organization_status ON work_orders (organization_id, status, finished_at DESC);

-- Cada tramo entre iniciar y pausar: solo cuenta la telemetría medida dentro de una sesión.
CREATE TABLE work_sessions (
    id              UUID PRIMARY KEY,
    organization_id UUID        NOT NULL,
    work_order_id   UUID        NOT NULL,
    machine_id      UUID        NOT NULL,
    -- Copia del ancho al iniciar: editar la máquina no cambia lo ya trabajado.
    working_width_m NUMERIC(5, 2) CHECK (working_width_m > 0),
    started_at      TIMESTAMPTZ NOT NULL,
    ended_at        TIMESTAMPTZ,
    CONSTRAINT ck_work_sessions_period CHECK (ended_at >= started_at),
    CONSTRAINT fk_work_sessions_order
        FOREIGN KEY (work_order_id, machine_id, organization_id)
            REFERENCES work_orders (id, machine_id, organization_id)
);

-- Impide que una máquina trabaje en dos órdenes, aunque se inicien a la vez.
CREATE UNIQUE INDEX uk_work_sessions_open_machine ON work_sessions (machine_id) WHERE ended_at IS NULL;
CREATE INDEX ix_work_sessions_order ON work_sessions (work_order_id, started_at);
