package com.agrometry.operations.repository;

import com.agrometry.operations.dto.WorkOrderResponse;
import com.agrometry.operations.model.WorkOrderStatus;
import com.agrometry.operations.model.WorkTask;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class WorkOrderQueryRepository {

    private static final String ORDER_QUERY = """
            SELECT o.*, round(100 * o.estimated_hectares / NULLIF(o.area, 0), 1) AS progress_pct
            FROM (
                SELECT w.id, w.organization_id, w.task, w.crop, w.establishment_id, e.name AS establishment_name,
                       w.field_id, f.name AS field_name, w.machine_id, m.code AS machine_code,
                       w.operator_id, p.full_name AS operator_name, w.planned_date, w.notes, w.status,
                       (SELECT min(s.started_at) FROM work_sessions s WHERE s.work_order_id = w.id) AS started_at,
                       w.finished_at, w.estimated_hectares, w.progress_updated_at, w.created_at,
                       CASE WHEN w.task <> 'TRANSPORTE' THEN COALESCE(w.target_hectares, f.area_hectares) END AS area
                FROM work_orders w
                JOIN establishments e ON e.id = w.establishment_id
                LEFT JOIN fields f ON f.id = w.field_id
                JOIN machines m ON m.id = w.machine_id
                JOIN operators p ON p.id = w.operator_id
            ) o
            WHERE o.organization_id = :organizationId
            """;

    private final JdbcClient jdbcClient;

    public WorkOrderQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Primero las abiertas, por fecha prevista; después las cerradas, desde la más reciente. */
    public Page<WorkOrderResponse> find(
            UUID organizationId, Collection<WorkOrderStatus> statuses, Pageable pageable) {
        List<String> names = statuses.stream().map(Enum::name).toList();
        List<WorkOrderResponse> orders = jdbcClient.sql(ORDER_QUERY + """
                  AND o.status IN (:statuses)
                ORDER BY o.finished_at DESC NULLS FIRST, o.planned_date NULLS LAST, o.created_at, o.id
                LIMIT :limit OFFSET :offset
                """)
                .param("organizationId", organizationId)
                .param("statuses", names)
                .param("limit", pageable.getPageSize())
                .param("offset", pageable.getOffset())
                .query((rs, row) -> toOrder(rs))
                .list();
        long total = jdbcClient.sql("""
                SELECT count(*) FROM work_orders WHERE organization_id = :organizationId AND status IN (:statuses)
                """)
                .param("organizationId", organizationId)
                .param("statuses", names)
                .query(Long.class)
                .single();
        return new PageImpl<>(orders, pageable, total);
    }

    public WorkOrderResponse findById(UUID organizationId, UUID id) {
        return jdbcClient.sql(ORDER_QUERY + " AND o.id = :id")
                .param("organizationId", organizationId)
                .param("id", id)
                .query((rs, row) -> toOrder(rs))
                .single();
    }

    private static WorkOrderResponse toOrder(ResultSet rs) throws SQLException {
        return new WorkOrderResponse(
                rs.getObject("id", UUID.class),
                WorkTask.valueOf(rs.getString("task")),
                rs.getString("crop"),
                rs.getObject("establishment_id", UUID.class),
                rs.getString("establishment_name"),
                rs.getObject("field_id", UUID.class),
                rs.getString("field_name"),
                rs.getObject("machine_id", UUID.class),
                rs.getString("machine_code"),
                rs.getObject("operator_id", UUID.class),
                rs.getString("operator_name"),
                rs.getObject("planned_date", LocalDate.class),
                rs.getString("notes"),
                WorkOrderStatus.valueOf(rs.getString("status")),
                instant(rs, "started_at"),
                instant(rs, "finished_at"),
                rs.getBigDecimal("area"),
                rs.getBigDecimal("estimated_hectares"),
                rs.getBigDecimal("progress_pct"),
                instant(rs, "progress_updated_at"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
