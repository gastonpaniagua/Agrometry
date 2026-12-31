ALTER TABLE users ADD CONSTRAINT uk_users_id_organization UNIQUE (id, organization_id);

CREATE TABLE machines (
    id               UUID PRIMARY KEY,
    organization_id  UUID          NOT NULL REFERENCES organizations (id),
    code             VARCHAR(40)   NOT NULL,
    type             VARCHAR(20)   NOT NULL,
    brand            VARCHAR(60)   NOT NULL,
    model            VARCHAR(60)   NOT NULL,
    manufacture_year INTEGER,
    power_hp         INTEGER,
    serial_number    VARCHAR(60),
    engine_hours     NUMERIC(10, 1) NOT NULL CHECK (engine_hours >= 0),
    working_width_m  NUMERIC(5, 2) CHECK (working_width_m > 0),
    notes            VARCHAR(1000),
    active           BOOLEAN       NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uk_machines_id_organization UNIQUE (id, organization_id),
    CONSTRAINT uk_machines_organization_code UNIQUE (organization_id, code),
    CONSTRAINT ck_machines_type CHECK (type IN
        ('TRACTOR', 'HARVESTER', 'SPRAYER', 'SEEDER', 'GRAIN_CART', 'TRUCK', 'OTHER'))
);

CREATE TABLE operators (
    id              UUID PRIMARY KEY,
    organization_id UUID         NOT NULL REFERENCES organizations (id),
    user_id         UUID,
    full_name       VARCHAR(120) NOT NULL,
    internal_code   VARCHAR(40),
    phone           VARCHAR(40),
    email           VARCHAR(254),
    notes           VARCHAR(1000),
    active          BOOLEAN      NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_operators_id_organization UNIQUE (id, organization_id),
    CONSTRAINT uk_operators_user UNIQUE (user_id),
    CONSTRAINT fk_operators_user FOREIGN KEY (user_id, organization_id) REFERENCES users (id, organization_id)
);

CREATE INDEX ix_operators_organization_name ON operators (organization_id, full_name, id);

CREATE TABLE devices (
    id               UUID PRIMARY KEY,
    organization_id  UUID         NOT NULL REFERENCES organizations (id),
    serial_number    VARCHAR(60)  NOT NULL,
    model            VARCHAR(60),
    firmware_version VARCHAR(40),
    notes            VARCHAR(1000),
    active           BOOLEAN      NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_devices_id_organization UNIQUE (id, organization_id),
    CONSTRAINT uk_devices_organization_serial UNIQUE (organization_id, serial_number)
);

CREATE TABLE operator_assignments (
    id              UUID PRIMARY KEY,
    organization_id UUID        NOT NULL,
    machine_id      UUID        NOT NULL,
    operator_id     UUID        NOT NULL,
    started_at      TIMESTAMPTZ NOT NULL,
    ended_at        TIMESTAMPTZ,
    CONSTRAINT ck_operator_assignments_period CHECK (ended_at >= started_at),
    CONSTRAINT fk_operator_assignments_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id),
    CONSTRAINT fk_operator_assignments_operator
        FOREIGN KEY (operator_id, organization_id) REFERENCES operators (id, organization_id)
);

-- Una sola asignación vigente por máquina; las cerradas quedan como historial.
CREATE UNIQUE INDEX uk_operator_assignments_current ON operator_assignments (machine_id) WHERE ended_at IS NULL;
CREATE INDEX ix_operator_assignments_machine ON operator_assignments (machine_id, started_at DESC);
CREATE INDEX ix_operator_assignments_operator ON operator_assignments (operator_id, started_at DESC);

CREATE TABLE device_installations (
    id              UUID PRIMARY KEY,
    organization_id UUID        NOT NULL,
    machine_id      UUID        NOT NULL,
    device_id       UUID        NOT NULL,
    installed_at    TIMESTAMPTZ NOT NULL,
    removed_at      TIMESTAMPTZ,
    CONSTRAINT ck_device_installations_period CHECK (removed_at >= installed_at),
    CONSTRAINT fk_device_installations_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id),
    CONSTRAINT fk_device_installations_device
        FOREIGN KEY (device_id, organization_id) REFERENCES devices (id, organization_id)
);

CREATE UNIQUE INDEX uk_device_installations_machine ON device_installations (machine_id) WHERE removed_at IS NULL;
CREATE UNIQUE INDEX uk_device_installations_device ON device_installations (device_id) WHERE removed_at IS NULL;
CREATE INDEX ix_device_installations_machine ON device_installations (machine_id, installed_at DESC);
CREATE INDEX ix_device_installations_device ON device_installations (device_id, installed_at DESC);
