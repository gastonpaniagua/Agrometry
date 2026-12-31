package com.agrometry.telemetry.repository;

import com.agrometry.fleet.entity.MachineType;
import com.agrometry.telemetry.dto.LocationResponse;
import com.agrometry.telemetry.dto.MachineStatusResponse;
import com.agrometry.telemetry.dto.TelemetryEventResponse;
import com.agrometry.telemetry.dto.TelemetrySeriesPointResponse;
import com.agrometry.telemetry.dto.TrackPointResponse;
import com.agrometry.telemetry.model.Connectivity;
import com.agrometry.telemetry.model.OperationalStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class TelemetryQueryRepository {

    private static final TypeReference<Map<String, Object>> EXTRAS = new TypeReference<>() {
    };

    private static final String EVENT_COLUMNS = """
            e.sequence_number, e.measured_at, e.received_at, e.operational_status AS event_status,
            ST_Y(e.location) AS event_latitude, ST_X(e.location) AS event_longitude,
            e.altitude_m, e.gps_accuracy_m, e.speed_kmh, e.heading_deg, e.engine_rpm, e.engine_temperature_c,
            e.engine_load_pct, e.engine_hours, e.oil_pressure_bar, e.battery_voltage, e.fuel_rate_lph,
            e.fuel_level_pct, e.implement_active, e.extras
            """;

    private static final String STATUS_QUERY = """
            SELECT m.id AS machine_id, m.code, m.type, s.operational_status, s.operational_status_measured_at,
                   s.connectivity, s.last_communication_at, s.location_measured_at, s.last_event_id,
                   ST_Y(s.location) AS latitude, ST_X(s.location) AS longitude,
            """ + EVENT_COLUMNS + """
            FROM machines m
            LEFT JOIN machine_status s ON s.machine_id = m.id
            LEFT JOIN telemetry_events e ON e.id = s.last_event_id
            WHERE m.organization_id = :organizationId
            """;

    private static final String HISTORY_FILTER = """
            FROM telemetry_events e
            WHERE e.organization_id = :organizationId AND e.machine_id = :machineId
              AND e.measured_at >= :from AND e.measured_at < :to
            """;

    /**
     * Los tramos se numeran antes de reducir los puntos: así un corte de señal no se confunde
     * con la distancia que agrega la propia reducción.
     */
    private static final String TRACK_QUERY = """
            WITH located AS (
                SELECT e.id, e.sequence_number, e.measured_at, e.location, e.speed_kmh, e.operational_status,
                       e.measured_at - lag(e.measured_at) OVER chronological > INTERVAL '5 minutes' AS after_gap
            """ + HISTORY_FILTER + """
                  AND e.location IS NOT NULL
                WINDOW chronological AS (ORDER BY e.measured_at, e.sequence_number, e.id)
            ), numbered AS (
                SELECT *,
                       count(*) FILTER (WHERE after_gap) OVER chronological AS segment,
                       row_number() OVER chronological AS position,
                       count(*) OVER () AS total
                FROM located
                WINDOW chronological AS (ORDER BY measured_at, sequence_number, id)
            )
            SELECT segment, measured_at, ST_Y(location) AS latitude, ST_X(location) AS longitude,
                   speed_kmh, operational_status
            FROM numbered
            WHERE (position - 1) % ceil(total / (:maxPoints - 1)::numeric)::bigint = 0 OR position = total
            ORDER BY position
            """;

    private static final String SERIES_QUERY = """
            SELECT date_bin(make_interval(secs => :intervalSeconds), e.measured_at, :from) AS bucket_start,
                   avg(e.speed_kmh) AS speed_kmh, avg(e.engine_rpm) AS engine_rpm,
                   avg(e.engine_temperature_c) AS engine_temperature_c,
                   max(e.engine_temperature_c) AS max_engine_temperature_c,
                   avg(e.fuel_level_pct) AS fuel_level_pct
            """ + HISTORY_FILTER + """
            GROUP BY bucket_start
            ORDER BY bucket_start
            """;

    private final JdbcClient jdbcClient;
    private final JsonMapper jsonMapper;

    public TelemetryQueryRepository(JdbcClient jdbcClient, JsonMapper jsonMapper) {
        this.jdbcClient = jdbcClient;
        this.jsonMapper = jsonMapper;
    }

    public Optional<MachineStatusResponse> findStatus(UUID organizationId, UUID machineId) {
        return jdbcClient.sql(STATUS_QUERY + " AND m.id = :machineId")
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .query((rs, row) -> toStatus(rs))
                .optional();
    }

    public List<MachineStatusResponse> findActiveMachinesStatus(UUID organizationId) {
        return jdbcClient.sql(STATUS_QUERY + " AND m.active ORDER BY m.code")
                .param("organizationId", organizationId)
                .query((rs, row) -> toStatus(rs))
                .list();
    }

    /** Del más reciente al más antiguo según la fecha de medición, no la de llegada. */
    public Page<TelemetryEventResponse> findHistory(
            UUID organizationId, UUID machineId, Instant from, Instant to, Pageable pageable) {
        Map<String, Object> filter = historyFilter(organizationId, machineId, from, to);
        List<TelemetryEventResponse> events = jdbcClient.sql("SELECT " + EVENT_COLUMNS + HISTORY_FILTER
                        + " ORDER BY e.measured_at DESC, e.sequence_number DESC, e.id DESC LIMIT :limit OFFSET :offset")
                .params(filter)
                .param("limit", pageable.getPageSize())
                .param("offset", pageable.getOffset())
                .query((rs, row) -> toEvent(rs))
                .list();
        long total = jdbcClient.sql("SELECT count(*) " + HISTORY_FILTER)
                .params(filter)
                .query(Long.class)
                .single();
        return new PageImpl<>(events, pageable, total);
    }

    /** En orden cronológico, incluida siempre la última posición. */
    public List<TrackPointResponse> findTrack(
            UUID organizationId, UUID machineId, Instant from, Instant to, int maxPoints) {
        return jdbcClient.sql(TRACK_QUERY)
                .params(historyFilter(organizationId, machineId, from, to))
                .param("maxPoints", maxPoints)
                .query((rs, row) -> new TrackPointResponse(
                        rs.getInt("segment"),
                        instant(rs, "measured_at"),
                        rs.getDouble("latitude"),
                        rs.getDouble("longitude"),
                        number(rs, "speed_kmh"),
                        enumValue(OperationalStatus.class, rs.getString("operational_status"))))
                .list();
    }

    public List<TelemetrySeriesPointResponse> findSeries(
            UUID organizationId, UUID machineId, Instant from, Instant to, long intervalSeconds) {
        return jdbcClient.sql(SERIES_QUERY)
                .params(historyFilter(organizationId, machineId, from, to))
                .param("intervalSeconds", intervalSeconds)
                .query((rs, row) -> new TelemetrySeriesPointResponse(
                        instant(rs, "bucket_start"),
                        number(rs, "speed_kmh"),
                        number(rs, "engine_rpm"),
                        number(rs, "engine_temperature_c"),
                        number(rs, "max_engine_temperature_c"),
                        number(rs, "fuel_level_pct")))
                .list();
    }

    private static Map<String, Object> historyFilter(
            UUID organizationId, UUID machineId, Instant from, Instant to) {
        return Map.of(
                "organizationId", organizationId,
                "machineId", machineId,
                "from", from.atOffset(ZoneOffset.UTC),
                "to", to.atOffset(ZoneOffset.UTC));
    }

    private MachineStatusResponse toStatus(ResultSet rs) throws SQLException {
        Double latitude = number(rs, "latitude");
        return new MachineStatusResponse(
                rs.getObject("machine_id", UUID.class),
                rs.getString("code"),
                MachineType.valueOf(rs.getString("type")),
                enumValue(OperationalStatus.class, rs.getString("operational_status")),
                instant(rs, "operational_status_measured_at"),
                enumValue(Connectivity.class, rs.getString("connectivity")),
                instant(rs, "last_communication_at"),
                latitude == null ? null : new LocationResponse(
                        latitude, number(rs, "longitude"), instant(rs, "location_measured_at")),
                rs.getObject("last_event_id") == null ? null : toEvent(rs));
    }

    private TelemetryEventResponse toEvent(ResultSet rs) throws SQLException {
        String extras = rs.getString("extras");
        return new TelemetryEventResponse(
                rs.getLong("sequence_number"),
                instant(rs, "measured_at"),
                instant(rs, "received_at"),
                enumValue(OperationalStatus.class, rs.getString("event_status")),
                number(rs, "event_latitude"),
                number(rs, "event_longitude"),
                number(rs, "altitude_m"),
                number(rs, "gps_accuracy_m"),
                number(rs, "speed_kmh"),
                number(rs, "heading_deg"),
                number(rs, "engine_rpm"),
                number(rs, "engine_temperature_c"),
                number(rs, "engine_load_pct"),
                number(rs, "engine_hours"),
                number(rs, "oil_pressure_bar"),
                number(rs, "battery_voltage"),
                number(rs, "fuel_rate_lph"),
                number(rs, "fuel_level_pct"),
                rs.getObject("implement_active", Boolean.class),
                extras == null ? null : jsonMapper.readValue(extras, EXTRAS));
    }

    private static Double number(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, Double.class);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String name) {
        return name == null ? null : Enum.valueOf(type, name);
    }
}
