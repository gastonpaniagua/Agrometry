package com.agrometry.alerts.repository;

import com.agrometry.alerts.dto.AlertResponse;
import com.agrometry.alerts.model.AlertCondition;
import com.agrometry.alerts.model.AlertRule;
import com.agrometry.alerts.model.AlertSeverity;
import com.agrometry.alerts.model.AlertStatus;
import com.agrometry.alerts.model.AlertType;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** SQL directo en lugar de JPA: evitar alertas repetidas depende de ON CONFLICT. */
@Repository
public class AlertRepository {

    private static final String SELECT = """
            SELECT a.id, a.machine_id, m.code AS machine_code, a.type, a.severity, a.status, a.threshold,
                   a.extreme_value, a.maintenance_plan_id, p.name AS maintenance_plan_name, a.started_at,
                   a.last_detected_at, a.resolved_at, u.full_name AS resolved_by_name
            FROM alerts a
            JOIN machines m ON m.id = a.machine_id
            LEFT JOIN maintenance_plans p ON p.id = a.maintenance_plan_id
            LEFT JOIN users u ON u.id = a.resolved_by
            WHERE a.organization_id = :organizationId
            """;

    private static final String FILTER = """
             AND (CAST(:status AS varchar) IS NULL OR a.status = CAST(:status AS varchar))
             AND (CAST(:machineId AS uuid) IS NULL OR a.machine_id = CAST(:machineId AS uuid))
            """;

    private final JdbcClient jdbcClient;

    public AlertRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Si ya hay una alerta activa del mismo tipo para la máquina, la actualiza en lugar de duplicarla. */
    public void raise(
            UUID organizationId, UUID machineId, AlertRule rule,
            BigDecimal extremeValue, Instant startedAt, Instant detectedAt) {
        String worst = rule.type().condition() == AlertCondition.MAYOR_QUE ? "GREATEST" : "LEAST";
        jdbcClient.sql("""
                INSERT INTO alerts AS current (
                    id, organization_id, machine_id, type, severity, status, threshold, extreme_value,
                    started_at, last_detected_at, created_at)
                VALUES (
                    :id, :organizationId, :machineId, :type, :severity, 'ACTIVA', CAST(:threshold AS numeric),
                    CAST(:extremeValue AS numeric), :startedAt, :detectedAt, :createdAt)
                ON CONFLICT (machine_id, type) WHERE status = 'ACTIVA' AND maintenance_plan_id IS NULL DO UPDATE SET
                    last_detected_at = GREATEST(current.last_detected_at, EXCLUDED.last_detected_at),
                    extreme_value = %s(current.extreme_value, EXCLUDED.extreme_value)
                """.formatted(worst))
                .param("id", UUID.randomUUID())
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .param("type", rule.type().name())
                .param("severity", rule.severity().name())
                .param("threshold", rule.threshold())
                .param("extremeValue", extremeValue)
                .param("startedAt", utc(startedAt))
                .param("detectedAt", utc(detectedAt))
                .param("createdAt", utc(Instant.now()))
                .update();
    }

    /** Una sola alerta activa por plan. Pasa de advertencia a crítica cuando el servicio vence. */
    public void raiseMaintenance(
            UUID organizationId, UUID machineId, UUID planId, AlertSeverity severity, Instant detectedAt) {
        jdbcClient.sql("""
                INSERT INTO alerts AS current (
                    id, organization_id, machine_id, maintenance_plan_id, type, severity, status,
                    started_at, last_detected_at, created_at)
                VALUES (
                    :id, :organizationId, :machineId, :planId, 'MANTENIMIENTO', :severity, 'ACTIVA',
                    :detectedAt, :detectedAt, :detectedAt)
                ON CONFLICT (maintenance_plan_id) WHERE status = 'ACTIVA' AND maintenance_plan_id IS NOT NULL
                DO UPDATE SET
                    severity = EXCLUDED.severity,
                    last_detected_at = GREATEST(current.last_detected_at, EXCLUDED.last_detected_at)
                """)
                .param("id", UUID.randomUUID())
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .param("planId", planId)
                .param("severity", severity.name())
                .param("detectedAt", utc(detectedAt))
                .update();
    }

    /** Sin usuario, queda como resuelta sola. */
    public void resolveMaintenance(UUID planId, UUID userId, Instant resolvedAt) {
        jdbcClient.sql("""
                UPDATE alerts SET status = 'RESUELTA', resolved_at = :resolvedAt, resolved_by = CAST(:userId AS uuid)
                WHERE maintenance_plan_id = :planId AND status = 'ACTIVA'
                """)
                .param("planId", planId)
                .param("userId", userId)
                .param("resolvedAt", utc(resolvedAt))
                .update();
    }

    public void resolveAutomatically(UUID machineId, AlertType type, Instant resolvedAt) {
        jdbcClient.sql("""
                UPDATE alerts SET status = 'RESUELTA', resolved_at = :resolvedAt
                WHERE machine_id = :machineId AND type = :type AND status = 'ACTIVA'
                """)
                .param("machineId", machineId)
                .param("type", type.name())
                .param("resolvedAt", utc(resolvedAt))
                .update();
    }

    /** Devuelve false si la alerta ya estaba resuelta. */
    public boolean resolveManually(UUID organizationId, UUID id, UUID userId, Instant resolvedAt) {
        return jdbcClient.sql("""
                UPDATE alerts SET status = 'RESUELTA', resolved_at = :resolvedAt, resolved_by = :userId
                WHERE id = :id AND organization_id = :organizationId AND status = 'ACTIVA'
                """)
                .param("id", id)
                .param("organizationId", organizationId)
                .param("userId", userId)
                .param("resolvedAt", utc(resolvedAt))
                .update() == 1;
    }

    public Optional<AlertResponse> findById(UUID organizationId, UUID id) {
        return jdbcClient.sql(SELECT + " AND a.id = :id")
                .param("organizationId", organizationId)
                .param("id", id)
                .query((rs, row) -> toResponse(rs))
                .optional();
    }

    public List<UUID> findMachinesWithActive(UUID organizationId, AlertType type) {
        return jdbcClient.sql("""
                SELECT machine_id FROM alerts
                WHERE organization_id = :organizationId AND type = :type AND status = 'ACTIVA'
                """)
                .param("organizationId", organizationId)
                .param("type", type.name())
                .query(UUID.class)
                .list();
    }

    /** Primero las activas y, entre ellas, las críticas. */
    public Page<AlertResponse> search(UUID organizationId, AlertStatus status, UUID machineId, Pageable pageable) {
        Map<String, Object> filter = new HashMap<>();
        filter.put("organizationId", organizationId);
        filter.put("status", status == null ? null : status.name());
        filter.put("machineId", machineId);

        List<AlertResponse> alerts = jdbcClient.sql(SELECT + FILTER + """
                 ORDER BY a.status = 'ACTIVA' DESC, a.status = 'ACTIVA' AND a.severity = 'CRITICA' DESC,
                          a.started_at DESC, a.id
                 LIMIT :limit OFFSET :offset
                """)
                .params(filter)
                .param("limit", pageable.getPageSize())
                .param("offset", pageable.getOffset())
                .query((rs, row) -> toResponse(rs))
                .list();
        long total = jdbcClient.sql(
                        "SELECT count(*) FROM alerts a WHERE a.organization_id = :organizationId" + FILTER)
                .params(filter)
                .query(Long.class)
                .single();
        return new PageImpl<>(alerts, pageable, total);
    }

    private static AlertResponse toResponse(ResultSet rs) throws SQLException {
        AlertType type = AlertType.valueOf(rs.getString("type"));
        return new AlertResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("machine_id", UUID.class),
                rs.getString("machine_code"),
                type,
                AlertSeverity.valueOf(rs.getString("severity")),
                AlertStatus.valueOf(rs.getString("status")),
                type.condition(),
                rs.getBigDecimal("threshold"),
                rs.getBigDecimal("extreme_value"),
                rs.getObject("maintenance_plan_id", UUID.class),
                rs.getString("maintenance_plan_name"),
                instant(rs, "started_at"),
                instant(rs, "last_detected_at"),
                instant(rs, "resolved_at"),
                rs.getString("resolved_by_name"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
