package com.agrometry.analytics.repository;

import com.agrometry.analytics.model.EngineUsage;
import com.agrometry.analytics.model.MachineUsage;
import com.agrometry.fleet.entity.MachineType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UsageQueryRepository {

    /** El L/ha solo usa órdenes con hectáreas, así que lo consumido en ellas se suma aparte. */
    private static final String USAGE_QUERY = """
            WITH usage AS (
                SELECT u.machine_id,
                       COALESCE(o.task <> 'TRANSPORTE' AND o.status <> 'CANCELADA'
                           AND o.estimated_hectares IS NOT NULL, false) AS in_order,
                       sum(u.working_seconds) AS working_seconds, sum(u.transport_seconds) AS transport_seconds,
                       sum(u.idle_seconds) AS idle_seconds, sum(u.fuel_measured_seconds) AS fuel_measured_seconds,
                       sum(u.fuel_liters) AS fuel_liters
                FROM machine_daily_usage u
                LEFT JOIN work_orders o ON o.id = u.work_order_id
                WHERE u.organization_id = :organizationId AND u.work_date BETWEEN :firstDay AND :lastDay
                GROUP BY u.machine_id, in_order
            ), areas AS (
                SELECT a.machine_id, sum(a.hectares)::double precision AS hectares,
                       bool_or(a.hectares IS NULL) AS missing_width
                FROM work_order_daily_areas a
                JOIN work_orders o ON o.id = a.work_order_id
                WHERE a.organization_id = :organizationId AND a.work_date BETWEEN :firstDay AND :lastDay
                  AND o.status <> 'CANCELADA'
                GROUP BY a.machine_id
            )
            SELECT m.id, m.code, m.type,
                   free.working_seconds AS free_working_seconds, free.transport_seconds AS free_transport_seconds,
                   free.idle_seconds AS free_idle_seconds, free.fuel_measured_seconds AS free_fuel_measured_seconds,
                   free.fuel_liters AS free_fuel_liters,
                   ordered.working_seconds AS order_working_seconds,
                   ordered.transport_seconds AS order_transport_seconds, ordered.idle_seconds AS order_idle_seconds,
                   ordered.fuel_measured_seconds AS order_fuel_measured_seconds,
                   ordered.fuel_liters AS order_fuel_liters,
                   a.hectares, COALESCE(a.missing_width, false) AS missing_width
            FROM machines m
            LEFT JOIN usage free ON free.machine_id = m.id AND NOT free.in_order
            LEFT JOIN usage ordered ON ordered.machine_id = m.id AND ordered.in_order
            LEFT JOIN areas a ON a.machine_id = m.id
            WHERE m.organization_id = :organizationId
              AND (m.active OR free.machine_id IS NOT NULL OR ordered.machine_id IS NOT NULL)
            ORDER BY m.code
            """;

    private final JdbcClient jdbcClient;

    public UsageQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Ambos días incluidos. Trae las máquinas activas y las dadas de baja que tengan datos en el período. */
    public List<MachineUsage> findUsage(UUID organizationId, LocalDate firstDay, LocalDate lastDay) {
        return jdbcClient.sql(USAGE_QUERY)
                .param("organizationId", organizationId)
                .param("firstDay", firstDay)
                .param("lastDay", lastDay)
                .query((rs, row) -> toUsage(rs))
                .list();
    }

    private static MachineUsage toUsage(ResultSet rs) throws SQLException {
        EngineUsage inOrders = engineUsage(rs, "order_");
        return new MachineUsage(
                rs.getObject("id", UUID.class),
                rs.getString("code"),
                MachineType.valueOf(rs.getString("type")),
                inOrders.plus(engineUsage(rs, "free_")),
                inOrders,
                rs.getObject("hectares", Double.class),
                rs.getBoolean("missing_width"));
    }

    /** Sin datos la suma es NULL, que getDouble lee como cero. */
    private static EngineUsage engineUsage(ResultSet rs, String prefix) throws SQLException {
        return new EngineUsage(
                rs.getDouble(prefix + "working_seconds"),
                rs.getDouble(prefix + "transport_seconds"),
                rs.getDouble(prefix + "idle_seconds"),
                rs.getDouble(prefix + "fuel_measured_seconds"),
                rs.getDouble(prefix + "fuel_liters"));
    }
}
