CREATE TABLE telemetry_events (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organization_id      UUID        NOT NULL,
    machine_id           UUID        NOT NULL,
    device_id            UUID        NOT NULL,
    sequence_number      BIGINT      NOT NULL,
    measured_at          TIMESTAMPTZ NOT NULL,
    received_at          TIMESTAMPTZ NOT NULL,
    location             geometry(Point, 4326),
    altitude_m           DOUBLE PRECISION,
    gps_accuracy_m       DOUBLE PRECISION,
    speed_kmh            DOUBLE PRECISION,
    heading_deg          DOUBLE PRECISION,
    engine_rpm           DOUBLE PRECISION,
    engine_temperature_c DOUBLE PRECISION,
    engine_load_pct      DOUBLE PRECISION,
    engine_hours         DOUBLE PRECISION,
    oil_pressure_bar     DOUBLE PRECISION,
    battery_voltage      DOUBLE PRECISION,
    fuel_rate_lph        DOUBLE PRECISION,
    fuel_level_pct       DOUBLE PRECISION,
    implement_active     BOOLEAN,
    extras               JSONB,
    CONSTRAINT uk_telemetry_events_natural_key UNIQUE (device_id, measured_at, sequence_number),
    CONSTRAINT fk_telemetry_events_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id),
    CONSTRAINT fk_telemetry_events_device
        FOREIGN KEY (device_id, organization_id) REFERENCES devices (id, organization_id)
);

CREATE INDEX ix_telemetry_events_machine_measured ON telemetry_events (machine_id, measured_at DESC);

-- Último dato conocido por máquina, para no recorrer el historial en cada consulta.
CREATE TABLE machine_status (
    machine_id            UUID PRIMARY KEY,
    organization_id       UUID NOT NULL,
    last_event_id         BIGINT REFERENCES telemetry_events (id),
    last_measured_at      TIMESTAMPTZ,
    last_communication_at TIMESTAMPTZ,
    location              geometry(Point, 4326),
    location_measured_at  TIMESTAMPTZ,
    CONSTRAINT fk_machine_status_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id)
);

CREATE INDEX ix_machine_status_organization ON machine_status (organization_id);
