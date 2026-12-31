package com.agrometry.alerts.repository;

import com.agrometry.alerts.model.AlertRule;
import com.agrometry.alerts.model.AlertRuleSource;
import com.agrometry.alerts.model.AlertSeverity;
import com.agrometry.alerts.model.AlertType;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AlertRuleRepository {

    private final JdbcClient jdbcClient;

    public AlertRuleRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** La regla de la máquina reemplaza a la de la organización, y esta a la inicial. */
    public Map<AlertType, AlertRule> findEffective(UUID organizationId, UUID machineId) {
        Map<AlertType, AlertRule> rules = new EnumMap<>(AlertType.class);
        for (AlertType type : AlertType.values()) {
            if (type.hasRule()) {
                rules.put(type, type.initialRule());
            }
        }
        jdbcClient.sql("""
                SELECT type, threshold, min_duration_seconds, severity, enabled, machine_id
                FROM alert_rules
                WHERE organization_id = :organizationId
                  AND (machine_id IS NULL OR machine_id = CAST(:machineId AS uuid))
                ORDER BY machine_id NULLS FIRST
                """)
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .query((rs, row) -> new AlertRule(
                        AlertType.valueOf(rs.getString("type")),
                        rs.getBigDecimal("threshold"),
                        rs.getObject("min_duration_seconds", Integer.class),
                        AlertSeverity.valueOf(rs.getString("severity")),
                        rs.getBoolean("enabled"),
                        rs.getObject("machine_id") == null ? AlertRuleSource.ORGANIZACION : AlertRuleSource.MAQUINA))
                .list()
                .forEach(rule -> rules.put(rule.type(), rule));
        return rules;
    }

    public void save(UUID organizationId, UUID machineId, AlertRule rule) {
        jdbcClient.sql("""
                INSERT INTO alert_rules (
                    organization_id, machine_id, type, threshold, min_duration_seconds, severity, enabled, updated_at)
                VALUES (
                    :organizationId, CAST(:machineId AS uuid), :type, CAST(:threshold AS numeric),
                    CAST(:minDurationSeconds AS integer), :severity, :enabled, :updatedAt)
                ON CONFLICT ON CONSTRAINT uk_alert_rules_scope DO UPDATE SET
                    threshold = EXCLUDED.threshold,
                    min_duration_seconds = EXCLUDED.min_duration_seconds,
                    severity = EXCLUDED.severity,
                    enabled = EXCLUDED.enabled,
                    updated_at = EXCLUDED.updated_at
                """)
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .param("type", rule.type().name())
                .param("threshold", rule.threshold())
                .param("minDurationSeconds", rule.minDurationSeconds())
                .param("severity", rule.severity().name())
                .param("enabled", rule.enabled())
                .param("updatedAt", Instant.now().atOffset(ZoneOffset.UTC))
                .update();
    }

    public void delete(UUID organizationId, UUID machineId, AlertType type) {
        jdbcClient.sql("""
                DELETE FROM alert_rules
                WHERE organization_id = :organizationId AND type = :type
                  AND machine_id IS NOT DISTINCT FROM CAST(:machineId AS uuid)
                """)
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .param("type", type.name())
                .update();
    }
}
