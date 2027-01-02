package com.agrometry.analytics.repository;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Mantiene el resumen diario. Recorre todas las organizaciones, de a una máquina y un día. */
@Repository
public class DailyUsageRepository {

    /**
     * Cada medición vale hasta la siguiente. Si están muy separadas, ese tramo no suma: no se sabe qué hizo la
     * máquina en el medio. Se lee un poco después del día para cerrar el tramo de la última medición.
     *
     * Las sesiones de una máquina no se superponen, así que unirlas no repite mediciones.
     */
    private static final String INSERT_DAY = """
            INSERT INTO machine_daily_usage (
                machine_id, organization_id, work_date, work_order_id,
                working_seconds, transport_seconds, idle_seconds, fuel_measured_seconds, fuel_liters)
            SELECT p.machine_id, p.organization_id, :day, s.work_order_id,
                   COALESCE(sum(p.seconds) FILTER (WHERE p.operational_status = 'TRABAJANDO'), 0),
                   COALESCE(sum(p.seconds) FILTER (WHERE p.operational_status = 'EN_TRANSPORTE'), 0),
                   COALESCE(sum(p.seconds) FILTER (WHERE p.operational_status = 'RALENTI'), 0),
                   COALESCE(sum(p.seconds) FILTER (WHERE p.fuel_rate_lph IS NOT NULL
                       AND p.operational_status IN ('TRABAJANDO', 'EN_TRANSPORTE', 'RALENTI')), 0),
                   COALESCE(sum(p.fuel_rate_lph * p.seconds) / 3600, 0)
            FROM (
                SELECT machine_id, organization_id, measured_at, operational_status, fuel_rate_lph,
                       date_part('epoch', lead(measured_at) OVER (ORDER BY measured_at, sequence_number, id)
                           - measured_at) AS seconds
                FROM telemetry_events
                WHERE machine_id = :machineId
                  AND measured_at >= :from AND measured_at < :to + make_interval(secs => :maxGapSeconds)
            ) p
            LEFT JOIN work_sessions s ON s.machine_id = p.machine_id
                AND p.measured_at >= s.started_at AND p.measured_at < COALESCE(s.ended_at, 'infinity')
            WHERE p.measured_at < :to AND p.seconds <= :maxGapSeconds
            GROUP BY p.machine_id, p.organization_id, s.work_order_id
            """;

    private final JdbcClient jdbcClient;

    public DailyUsageRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public record MachineDay(UUID machineId, LocalDate day) {
    }

    /** Bloquea la fila hasta el final de la transacción: dos actualizaciones a la vez se pisarían. */
    public long lockLastEventId() {
        return jdbcClient.sql("SELECT last_event_id FROM usage_refresh FOR UPDATE").query(Long.class).single();
    }

    public long findMaxEventId() {
        return jdbcClient.sql("SELECT COALESCE(max(id), 0) FROM telemetry_events").query(Long.class).single();
    }

    public void saveLastEventId(long lastEventId) {
        jdbcClient.sql("UPDATE usage_refresh SET last_event_id = :lastEventId")
                .param("lastEventId", lastEventId)
                .update();
    }

    /** Días con eventos nuevos, aunque sean atrasados. Uno de recién empezado el día también cierra el anterior. */
    public List<MachineDay> findChangedDays(long afterEventId, ZoneId zone, Duration maxGap) {
        return jdbcClient.sql("""
                SELECT DISTINCT e.machine_id, (moment AT TIME ZONE :zone)::date AS day
                FROM telemetry_events e
                CROSS JOIN LATERAL (
                    VALUES (e.measured_at), (e.measured_at - make_interval(secs => :maxGapSeconds))) touched (moment)
                WHERE e.id > :afterEventId
                """)
                .param("zone", zone.getId())
                .param("maxGapSeconds", maxGap.toSeconds())
                .param("afterEventId", afterEventId)
                .query((rs, row) -> new MachineDay(
                        rs.getObject("machine_id", UUID.class), rs.getObject("day", LocalDate.class)))
                .list();
    }

    public void recalculate(MachineDay machineDay, ZoneId zone, Duration maxGap) {
        jdbcClient.sql("DELETE FROM machine_daily_usage WHERE machine_id = :machineId AND work_date = :day")
                .param("machineId", machineDay.machineId())
                .param("day", machineDay.day())
                .update();
        jdbcClient.sql(INSERT_DAY)
                .param("machineId", machineDay.machineId())
                .param("day", machineDay.day())
                .param("from", startOf(machineDay.day(), zone))
                .param("to", startOf(machineDay.day().plusDays(1), zone))
                .param("maxGapSeconds", maxGap.toSeconds())
                .update();
    }

    private static OffsetDateTime startOf(LocalDate day, ZoneId zone) {
        return day.atStartOfDay(zone).toInstant().atOffset(ZoneOffset.UTC);
    }
}
