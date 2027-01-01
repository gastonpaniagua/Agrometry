package com.agrometry.operations.repository;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Estima la superficie trabajada a partir del recorrido. Recorre todas las organizaciones, orden por orden. */
@Repository
public class WorkProgressRepository {

    /**
     * La franja que cubre la máquina es su recorrido ensanchado al ancho de labor. Al ser una sola figura,
     * lo que se superpone cuenta una vez; recortarla con el lote descarta lo de afuera.
     *
     * Se mide en metros, en la zona UTM del lote, y se pasa a hectáreas por proporción con la superficie
     * del lote: así la deformación de la proyección se cancela y el avance nunca supera el 100 %.
     *
     * Ensanchar de una vez un recorrido de varios días es lento, porque se cruza consigo mismo miles de veces.
     * Se ensancha de a 400 puntos y se unen los trozos, que comparten un punto para no dejar huecos.
     */
    private static final String UPDATE_PROGRESS = """
            WITH target AS (
                SELECT o.id, f.area_hectares, ST_Transform(f.boundary, zone.srid) AS boundary, zone.srid
                FROM work_orders o
                JOIN fields f ON f.id = o.field_id
                CROSS JOIN LATERAL (
                    SELECT CASE WHEN ST_Y(ST_Centroid(f.boundary)) < 0 THEN 32700 ELSE 32600 END
                           + floor((ST_X(ST_Centroid(f.boundary)) + 180) / 6)::int + 1 AS srid
                ) zone
                WHERE o.id = :orderId
            ), points AS (
                SELECT s.id AS session_id, s.working_width_m, e.measured_at, e.sequence_number, e.id, e.location,
                       e.operational_status = 'TRABAJANDO' AS working,
                       COALESCE(lag(e.operational_status) OVER chronological = 'TRABAJANDO'
                           AND e.measured_at - lag(e.measured_at) OVER chronological
                               <= make_interval(secs => :maxGapSeconds), false) AS follows_work
                FROM work_sessions s
                JOIN telemetry_events e ON e.machine_id = s.machine_id AND e.organization_id = s.organization_id
                    AND e.measured_at >= s.started_at AND e.measured_at < COALESCE(s.ended_at, 'infinity')
                WHERE s.work_order_id = :orderId AND e.location IS NOT NULL
                WINDOW chronological AS (PARTITION BY s.id ORDER BY e.measured_at, e.sequence_number, e.id)
            ), numbered AS (
                SELECT session_id, working_width_m, location,
                       count(*) FILTER (WHERE NOT follows_work) OVER chronological AS segment,
                       row_number() OVER chronological AS position
                FROM points
                WHERE working
                WINDOW chronological AS (PARTITION BY session_id ORDER BY measured_at, sequence_number, id)
            ), pieces AS (
                SELECT *, position / 400 AS piece FROM numbered
                UNION ALL
                SELECT *, position / 400 - 1 FROM numbered WHERE position % 400 = 0
            ), swaths AS (
                SELECT ST_Buffer(
                           ST_Simplify(ST_Transform(ST_MakeLine(location ORDER BY position), srid), 0.5),
                           working_width_m / 2, 'endcap=flat quad_segs=4') AS covered
                FROM pieces CROSS JOIN target
                GROUP BY session_id, working_width_m, segment, piece, srid
                HAVING count(*) > 1
            ), worked AS (
                SELECT ST_Union(covered) AS covered FROM swaths
            )
            UPDATE work_orders o
            SET target_hectares = t.area_hectares,
                estimated_hectares = CASE WHEN NOT EXISTS (
                        SELECT 1 FROM work_sessions s WHERE s.work_order_id = o.id AND s.working_width_m IS NULL)
                    THEN round((t.area_hectares * COALESCE(
                        ST_Area(ST_Intersection(w.covered, t.boundary)) / ST_Area(t.boundary), 0))::numeric, 2) END,
                progress_updated_at = :now
            FROM target t CROSS JOIN worked w
            WHERE o.id = t.id
            """;

    private final JdbcClient jdbcClient;

    public WorkProgressRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * Órdenes iniciadas cuya telemetría, sesiones o lote cambiaron desde el último cálculo. El margen cubre
     * lo que se estaba guardando mientras se calculaba.
     */
    public List<UUID> findOutdated(Instant finishedSince, Duration margin) {
        return jdbcClient.sql("""
                SELECT o.id
                FROM work_orders o
                JOIN fields f ON f.id = o.field_id
                WHERE o.task <> 'TRANSPORTE'
                  AND (o.status IN ('EN_CURSO', 'PAUSADA') OR (o.status = 'TERMINADA' AND o.finished_at >= :finishedSince))
                  AND (o.progress_updated_at IS NULL
                       OR GREATEST(o.updated_at, f.updated_at)
                           > o.progress_updated_at - make_interval(secs => :marginSeconds)
                       OR EXISTS (
                           SELECT 1
                           FROM work_sessions s
                           JOIN telemetry_events e ON e.machine_id = s.machine_id
                               AND e.measured_at >= s.started_at AND e.measured_at < COALESCE(s.ended_at, 'infinity')
                           WHERE s.work_order_id = o.id
                             AND e.received_at > o.progress_updated_at - make_interval(secs => :marginSeconds)))
                ORDER BY o.progress_updated_at NULLS FIRST
                """)
                .param("finishedSince", finishedSince.atOffset(ZoneOffset.UTC))
                .param("marginSeconds", margin.toSeconds())
                .query(UUID.class)
                .list();
    }

    public void updateProgress(UUID orderId, Duration maxTrackGap, Instant now) {
        jdbcClient.sql(UPDATE_PROGRESS)
                .param("orderId", orderId)
                .param("maxGapSeconds", maxTrackGap.toSeconds())
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update();
    }
}
