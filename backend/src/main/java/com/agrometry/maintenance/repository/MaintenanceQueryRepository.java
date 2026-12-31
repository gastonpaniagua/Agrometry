package com.agrometry.maintenance.repository;

import com.agrometry.maintenance.dto.MaintenanceRecordResponse;
import com.agrometry.maintenance.model.Currency;
import com.agrometry.maintenance.model.MaintenancePlanState;
import com.agrometry.maintenance.model.MaintenanceType;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class MaintenanceQueryRepository {

    /** GREATEST ignora los NULL: sin telemetría quedan las horas cargadas a mano. */
    private static final String CURRENT_HOURS = "GREATEST(m.engine_hours, round(s.engine_hours::numeric, 1))";

    /**
     * El último servicio es el de fecha más nueva y no el último cargado: registrar uno viejo no reinicia el plan.
     * Entre dos del mismo día vale el último cargado, que permite corregir un error.
     */
    private static final String PLAN_QUERY = """
            SELECT p.id, p.organization_id, p.machine_id, m.code AS machine_code, p.name,
                   p.interval_hours, p.interval_days,
                   COALESCE(r.service_date, p.start_date) AS last_service_date,
                   COALESCE(r.engine_hours, p.start_hours) AS last_service_hours,
                   %s AS current_hours,
                   p.active, p.active AND m.active AS monitored
            FROM maintenance_plans p
            JOIN machines m ON m.id = p.machine_id
            LEFT JOIN machine_status s ON s.machine_id = m.id
            LEFT JOIN LATERAL (
                SELECT service_date, engine_hours
                FROM maintenance_records
                WHERE plan_id = p.id AND service_date >= p.start_date
                ORDER BY service_date DESC, created_at DESC
                LIMIT 1
            ) r ON true
            """.formatted(CURRENT_HOURS);

    private static final String RECORD_FILTER = """
            WHERE r.organization_id = :organizationId
              AND (CAST(:machineId AS uuid) IS NULL OR r.machine_id = CAST(:machineId AS uuid))
            """;

    private static final String RECORD_QUERY = """
            SELECT r.id, r.machine_id, m.code AS machine_code, r.plan_id, r.description, r.service_date,
                   r.engine_hours, r.parts, r.cost, r.currency, u.full_name AS created_by_name
            FROM maintenance_records r
            JOIN machines m ON m.id = r.machine_id
            LEFT JOIN users u ON u.id = r.created_by
            """;

    private final JdbcClient jdbcClient;

    public MaintenanceQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<MaintenancePlanState> findPlans(UUID organizationId, UUID machineId, boolean includeInactive) {
        return jdbcClient.sql(PLAN_QUERY + """
                WHERE p.organization_id = :organizationId
                  AND (CAST(:machineId AS uuid) IS NULL OR p.machine_id = CAST(:machineId AS uuid))
                  AND (:includeInactive OR (p.active AND m.active))
                """)
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .param("includeInactive", includeInactive)
                .query((rs, row) -> toPlan(rs))
                .list();
    }

    public MaintenancePlanState findPlan(UUID organizationId, UUID id) {
        return jdbcClient.sql(PLAN_QUERY + "WHERE p.organization_id = :organizationId AND p.id = :id")
                .param("organizationId", organizationId)
                .param("id", id)
                .query((rs, row) -> toPlan(rs))
                .single();
    }

    /** De todas las organizaciones, para la revisión programada. Incluye los de baja que conservan una alerta. */
    public List<MaintenancePlanState> findPlansToCheck() {
        return jdbcClient.sql(PLAN_QUERY + """
                WHERE (p.active AND m.active)
                   OR EXISTS (SELECT 1 FROM alerts a WHERE a.maintenance_plan_id = p.id AND a.status = 'ACTIVA')
                """)
                .query((rs, row) -> toPlan(rs))
                .list();
    }

    public BigDecimal findCurrentHours(UUID organizationId, UUID machineId) {
        return jdbcClient.sql("SELECT " + CURRENT_HOURS + """
                 FROM machines m
                LEFT JOIN machine_status s ON s.machine_id = m.id
                WHERE m.organization_id = :organizationId AND m.id = :machineId
                """)
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .query(BigDecimal.class)
                .single();
    }

    public Page<MaintenanceRecordResponse> findRecords(UUID organizationId, UUID machineId, Pageable pageable) {
        Map<String, Object> filter = new HashMap<>();
        filter.put("organizationId", organizationId);
        filter.put("machineId", machineId);

        List<MaintenanceRecordResponse> records = jdbcClient.sql(RECORD_QUERY + RECORD_FILTER + """
                ORDER BY r.service_date DESC, r.created_at DESC, r.id
                LIMIT :limit OFFSET :offset
                """)
                .params(filter)
                .param("limit", pageable.getPageSize())
                .param("offset", pageable.getOffset())
                .query((rs, row) -> toRecord(rs))
                .list();
        long total = jdbcClient.sql("SELECT count(*) FROM maintenance_records r " + RECORD_FILTER)
                .params(filter)
                .query(Long.class)
                .single();
        return new PageImpl<>(records, pageable, total);
    }

    public MaintenanceRecordResponse findRecord(UUID organizationId, UUID id) {
        return jdbcClient.sql(RECORD_QUERY + "WHERE r.organization_id = :organizationId AND r.id = :id")
                .param("organizationId", organizationId)
                .param("id", id)
                .query((rs, row) -> toRecord(rs))
                .single();
    }

    private static MaintenancePlanState toPlan(ResultSet rs) throws SQLException {
        return new MaintenancePlanState(
                rs.getObject("id", UUID.class),
                rs.getObject("organization_id", UUID.class),
                rs.getObject("machine_id", UUID.class),
                rs.getString("machine_code"),
                rs.getString("name"),
                rs.getObject("interval_hours", Integer.class),
                rs.getObject("interval_days", Integer.class),
                rs.getObject("last_service_date", LocalDate.class),
                rs.getBigDecimal("last_service_hours"),
                rs.getBigDecimal("current_hours"),
                rs.getBoolean("active"),
                rs.getBoolean("monitored"));
    }

    private static MaintenanceRecordResponse toRecord(ResultSet rs) throws SQLException {
        UUID planId = rs.getObject("plan_id", UUID.class);
        String currency = rs.getString("currency");
        return new MaintenanceRecordResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("machine_id", UUID.class),
                rs.getString("machine_code"),
                planId,
                planId == null ? MaintenanceType.CORRECTIVO : MaintenanceType.PREVENTIVO,
                rs.getString("description"),
                rs.getObject("service_date", LocalDate.class),
                rs.getBigDecimal("engine_hours"),
                rs.getString("parts"),
                rs.getBigDecimal("cost"),
                currency == null ? null : Currency.valueOf(currency),
                rs.getString("created_by_name"));
    }
}
