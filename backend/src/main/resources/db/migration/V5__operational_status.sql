-- El estado se guarda en cada evento para poder sumar después horas trabajadas y en ralentí.
-- Es NULL cuando faltan los sensores necesarios para determinarlo.
ALTER TABLE telemetry_events
    ADD COLUMN operational_status VARCHAR(20),
    ADD CONSTRAINT ck_telemetry_events_operational_status CHECK (operational_status IN
        ('DETENIDA', 'RALENTI', 'TRABAJANDO', 'EN_TRANSPORTE'));

-- Conectividad y estado operativo son independientes: sin señal se conserva el último estado conocido.
ALTER TABLE machine_status
    ADD COLUMN operational_status             VARCHAR(20),
    ADD COLUMN operational_status_measured_at TIMESTAMPTZ,
    ADD COLUMN connectivity                   VARCHAR(20),
    ADD CONSTRAINT ck_machine_status_operational_status CHECK (operational_status IN
        ('DETENIDA', 'RALENTI', 'TRABAJANDO', 'EN_TRANSPORTE')),
    ADD CONSTRAINT ck_machine_status_connectivity CHECK (connectivity IN ('EN_LINEA', 'SIN_COMUNICACION'));

-- La tarea programada corrige enseguida las que ya superaron el umbral.
UPDATE machine_status SET connectivity = 'EN_LINEA' WHERE last_communication_at IS NOT NULL;
