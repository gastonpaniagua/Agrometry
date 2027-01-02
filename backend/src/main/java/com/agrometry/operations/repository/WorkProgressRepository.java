package com.agrometry.operations.repository;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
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
     *
     * También se corta al cambiar el día local, para guardar las hectáreas de cada uno. Lo que se superpone entre
     * días se reparte en proporción: así la suma de los días coincide con el total de la orden.
     */
    private static final String UPDATE_PROGRESS = """
            WITH target AS (
                SELECT o.id, o.organization_id, o.machine_id, f.area_hectares, ST_Transform(f.boundary, zone.srid) AS boundary, zone.srid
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
                       (measured_at AT TIME ZONE :zone)::date AS work_date,
                       count(*) FILTER (WHERE NOT follows_work) OVER chronological AS segment,
                       row_number() OVER chronological AS position
                FROM points
                WHERE working
                WINDOW chronological AS (PARTITION BY session_id ORDER BY measured_at, sequence_number, id)
            ), cuts AS (
                SELECT *, lag(work_date) OVER in_order AS previous_date,
                       position % 400 = 0 OR COALESCE(lag(work_date) OVER in_order <> work_date, false) AS opens_piece
                FROM numbered
                WINDOW in_order AS (PARTITION BY session_id ORDER BY position)
            ), numbered_pieces AS (
                SELECT *, count(*) FILTER (WHERE opens_piece) OVER in_order AS piece
                FROM cuts
                WINDOW in_order AS (PARTITION BY session_id ORDER BY position)
            ), pieces AS (
                SELECT session_id, working_width_m, location, position, segment, piece, work_date
                FROM numbered_pieces
                UNION ALL
                SELECT session_id, working_width_m, location, position, segment, piece - 1, previous_date
                FROM numbered_pieces WHERE opens_piece
            ), swaths AS (
                SELECT work_date,
                       ST_Buffer(
                           ST_Simplify(ST_Transform(ST_MakeLine(location ORDER BY position), srid), 0.5),
                           working_width_m / 2, 'endcap=flat quad_segs=4') AS covered
                FROM pieces CROSS JOIN target
                GROUP BY session_id, working_width_m, segment, piece, work_date, srid
                HAVING count(*) > 1
            ), days AS MATERIALIZED (
                SELECT s.work_date, ST_Intersection(ST_Union(s.covered), t.boundary) AS covered
                FROM swaths s CROSS JOIN target t
                GROUP BY s.work_date, t.boundary
            ), total AS (
                SELECT t.*,
                       CASE WHEN NOT EXISTS (
                               SELECT 1 FROM work_sessions s WHERE s.work_order_id = t.id AND s.working_width_m IS NULL)
                           THEN round((t.area_hectares * COALESCE(
                               (SELECT ST_Area(ST_Union(covered)) FROM days) / ST_Area(t.boundary), 0))::numeric, 2)
                       END AS hectares
                FROM target t
            ), removed_days AS (
                DELETE FROM work_order_daily_areas
                WHERE work_order_id = :orderId AND work_date NOT IN (SELECT work_date FROM days)
            ), saved_days AS (
                INSERT INTO work_order_daily_areas (work_order_id, organization_id, machine_id, work_date, hectares)
                SELECT t.id, t.organization_id, t.machine_id, d.work_date,
                       t.hectares * COALESCE(
                           ST_Area(d.covered) / NULLIF(sum(ST_Area(d.covered)) OVER (), 0), 0)::numeric
                FROM days d CROSS JOIN total t
                ON CONFLICT (work_order_id, work_date) DO UPDATE SET hectares = EXCLUDED.hectares
            )
            UPDATE work_orders o
            SET target_hectares = t.area_hectares,
                estimated_hectares = t.hectares,
                progress_updated_at = :now
            FROM total t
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
                  AND (o.status IN ('EN_CURSO', 'PAUSADA') OR (o.status = 'TERMINADA'
                       AND (o.finished_at >= :finishedSince OR o.progress_updated_at IS NULL)))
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

    public void updateProgress(UUID orderId, Duration maxTrackGap, ZoneId zone, Instant now) {
        jdbcClient.sql(UPDATE_PROGRESS)
                .param("orderId", orderId)
                .param("maxGapSeconds", maxTrackGap.toSeconds())
                .param("zone", zone.getId())
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update();
    }
}
