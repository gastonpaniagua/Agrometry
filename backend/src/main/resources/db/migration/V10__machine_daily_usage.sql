-- Resumen por máquina, día local y orden: sumar un mes desde telemetry_events lleva varios segundos.
CREATE TABLE machine_daily_usage (
    machine_id            UUID             NOT NULL,
    organization_id       UUID             NOT NULL,
    work_date             DATE             NOT NULL,
    -- NULL para lo hecho fuera de una orden.
    work_order_id         UUID,
    working_seconds       DOUBLE PRECISION NOT NULL,
    transport_seconds     DOUBLE PRECISION NOT NULL,
    idle_seconds          DOUBLE PRECISION NOT NULL,
    -- Parte del tiempo con motor encendido en la que se midió el consumo.
    fuel_measured_seconds DOUBLE PRECISION NOT NULL,
    fuel_liters           DOUBLE PRECISION NOT NULL,
    CONSTRAINT uk_machine_daily_usage UNIQUE NULLS NOT DISTINCT (machine_id, work_date, work_order_id),
    CONSTRAINT fk_machine_daily_usage_machine
        FOREIGN KEY (machine_id, organization_id) REFERENCES machines (id, organization_id),
    CONSTRAINT fk_machine_daily_usage_order
        FOREIGN KEY (work_order_id, machine_id, organization_id)
            REFERENCES work_orders (id, machine_id, organization_id)
);

CREATE INDEX ix_machine_daily_usage_organization_date ON machine_daily_usage (organization_id, work_date);

-- Una sola fila: hasta qué evento se resumió. Empieza en cero para incluir el historial existente.
CREATE TABLE usage_refresh (
    id            BOOLEAN PRIMARY KEY DEFAULT true CHECK (id),
    last_event_id BIGINT NOT NULL
);

INSERT INTO usage_refresh (last_event_id) VALUES (0);
