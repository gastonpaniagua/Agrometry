package com.agrometry.demo;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Agrega RPM, consumo y ralentí al recorrido histórico de las órdenes, para que los reportes tengan datos. Va aparte
 * para completar también las demos creadas antes de que existieran los reportes.
 */
@Component
@Profile("demo")
class DemoEngineDataSeeder {

    private static final Logger log = LoggerFactory.getLogger(DemoEngineDataSeeder.class);

    /**
     * Mediciones históricas sin completar. Las del simulador nunca coinciden: las numera a partir de la hora actual,
     * siempre informa las RPM y sus mensajes llegan después de medirse.
     */
    private static final String PENDING = """
            e.machine_id = s.machine_id AND e.organization_id = s.organization_id
            AND e.sequence_number < 10000 AND e.received_at = e.measured_at
            AND e.engine_rpm IS NULL AND e.fuel_rate_lph IS NULL
            """;

    /**
     * Cada sesión histórica es una jornada: 20 minutos en ralentí antes de empezarla y 25 después de terminarla.
     * La última medición no tiene una siguiente, así que no suma tiempo.
     */
    private static final String INSERT_IDLE = """
            WITH workdays AS (
                SELECT s.organization_id, s.machine_id, s.started_at, s.ended_at, track.*
                FROM work_sessions s
                CROSS JOIN LATERAL (
                    SELECT (array_agg(e.device_id))[1] AS device_id,
                           (array_agg(e.location ORDER BY e.measured_at))[1] AS first_location,
                           (array_agg(e.location ORDER BY e.measured_at DESC))[1] AS last_location
                    FROM telemetry_events e
                    WHERE e.measured_at >= s.started_at AND e.measured_at < s.ended_at AND %s
                ) track
                WHERE s.organization_id = :organizationId AND track.device_id IS NOT NULL
            )
            INSERT INTO telemetry_events (
                organization_id, machine_id, device_id, sequence_number, measured_at, received_at, location,
                speed_kmh, implement_active, operational_status)
            SELECT w.organization_id, w.machine_id, w.device_id, idle.n, idle.measured_at, idle.measured_at,
                   idle.location, 0, false, 'RALENTI'
            FROM workdays w
            CROSS JOIN LATERAL (
                SELECT n, w.started_at - n * interval '30 seconds', w.first_location FROM generate_series(1, 40) n
                UNION ALL
                SELECT n, w.ended_at + (n - 1) * interval '30 seconds', w.last_location FROM generate_series(1, 51) n
            ) idle (n, measured_at, location)
            """.formatted(PENDING);

    /** Las mismas RPM, carga, consumo por HP y variación que usa el simulador en vehicle.py. */
    private static final String FILL_ENGINE_DATA = """
            UPDATE telemetry_events e
            SET engine_rpm = round(engine.rpm * (0.98 + random() * 0.04)),
                fuel_rate_lph = round(
                    (COALESCE(m.power_hp, 150) * engine.load * 0.19 * (0.95 + random() * 0.1))::numeric, 1)
            FROM work_sessions s
            JOIN machines m ON m.id = s.machine_id
            CROSS JOIN (VALUES ('TRABAJANDO', 1950, 0.75), ('EN_TRANSPORTE', 1700, 0.45), ('RALENTI', 850, 0.10))
                engine (status, rpm, load)
            WHERE s.organization_id = :organizationId AND engine.status = e.operational_status
              AND e.measured_at >= s.started_at - interval '20 minutes'
              AND e.measured_at <= s.ended_at + interval '25 minutes'
              AND %s
            """.formatted(PENDING);

    private final JdbcClient jdbcClient;

    DemoEngineDataSeeder(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Lo ya completado deja de estar pendiente, así que repetirlo no cambia nada. */
    void complete(UUID organizationId) {
        jdbcClient.sql(INSERT_IDLE).param("organizationId", organizationId).update();
        int completed = jdbcClient.sql(FILL_ENGINE_DATA).param("organizationId", organizationId).update();
        if (completed > 0) {
            // El resumen diario solo mira eventos nuevos: desde cero, también toma los que se modificaron.
            jdbcClient.sql("UPDATE usage_refresh SET last_event_id = 0").update();
            log.info("Consumo y ralentí agregados a {} mediciones históricas", completed);
        }
    }
}
