package com.agrometry.alerts.repository;

import com.agrometry.alerts.model.AlertCondition;
import com.agrometry.alerts.model.AlertType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AlertConditionRepository {

    /** Desde cuándo la variable está fuera de rango (o normal) y su peor valor en ese lapso. */
    public record State(Instant since, BigDecimal extremeValue) {
    }

    private final JdbcClient jdbcClient;

    public AlertConditionRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * La cuenta vuelve a empezar si la variable cambia de lado del umbral o si faltaron datos.
     * Devuelve vacío si ya se había evaluado una medición igual o más nueva.
     */
    public Optional<State> record(
            UUID organizationId, UUID machineId, AlertType type, boolean breached,
            BigDecimal value, Instant measuredAt, Duration maxGap) {
        String worst = type.condition() == AlertCondition.MAYOR_QUE ? "GREATEST" : "LEAST";
        String continues = """
                current.breached = EXCLUDED.breached
                AND EXCLUDED.last_measured_at - current.last_measured_at <= make_interval(secs => :maxGapSeconds)
                """;
        return jdbcClient.sql("""
                INSERT INTO alert_conditions AS current (
                    machine_id, type, organization_id, breached, since, last_measured_at, extreme_value)
                VALUES (:machineId, :type, :organizationId, :breached, :measuredAt, :measuredAt, :value)
                ON CONFLICT (machine_id, type) DO UPDATE SET
                    breached = EXCLUDED.breached,
                    since = CASE WHEN %1$s THEN current.since ELSE EXCLUDED.since END,
                    extreme_value = CASE WHEN %1$s
                        THEN %2$s(current.extreme_value, EXCLUDED.extreme_value) ELSE EXCLUDED.extreme_value END,
                    last_measured_at = EXCLUDED.last_measured_at
                WHERE EXCLUDED.last_measured_at > current.last_measured_at
                RETURNING since, extreme_value
                """.formatted(continues, worst))
                .param("machineId", machineId)
                .param("type", type.name())
                .param("organizationId", organizationId)
                .param("breached", breached)
                .param("measuredAt", measuredAt.atOffset(ZoneOffset.UTC))
                .param("value", value)
                .param("maxGapSeconds", (double) maxGap.toSeconds())
                .query((rs, row) -> new State(
                        rs.getObject("since", OffsetDateTime.class).toInstant(), rs.getBigDecimal("extreme_value")))
                .optional();
    }

    public void reset(UUID machineId, AlertType type) {
        jdbcClient.sql("DELETE FROM alert_conditions WHERE machine_id = :machineId AND type = :type")
                .param("machineId", machineId)
                .param("type", type.name())
                .update();
    }
}
