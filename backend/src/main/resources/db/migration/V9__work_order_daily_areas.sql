-- Hectáreas de cada orden repartidas por día local, para poder informar un período que no coincide con la orden.
CREATE TABLE work_order_daily_areas (
    work_order_id   UUID NOT NULL,
    organization_id UUID NOT NULL,
    machine_id      UUID NOT NULL,
    work_date       DATE NOT NULL,
    -- NULL si se trabajó pero falta el ancho de labor.
    hectares        NUMERIC(14, 4) CHECK (hectares >= 0),
    PRIMARY KEY (work_order_id, work_date),
    CONSTRAINT fk_work_order_daily_areas_order
        FOREIGN KEY (work_order_id, machine_id, organization_id)
            REFERENCES work_orders (id, machine_id, organization_id)
);

CREATE INDEX ix_work_order_daily_areas_machine_date ON work_order_daily_areas (machine_id, work_date);

-- Sin fecha de cálculo, la tarea de avance las vuelve a procesar una vez y completa el reparto.
UPDATE work_orders SET progress_updated_at = NULL WHERE status IN ('EN_CURSO', 'PAUSADA', 'TERMINADA');
