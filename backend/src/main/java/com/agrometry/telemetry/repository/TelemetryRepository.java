package com.agrometry.telemetry.repository;

import com.agrometry.telemetry.dto.TelemetryPayload;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** SQL directo en lugar de JPA: la ingesta depende de ON CONFLICT para ser idempotente. */
@Repository
public class TelemetryRepository {

    private static final String POINT =
            "ST_SetSRID(ST_MakePoint(CAST(:longitude AS double precision), CAST(:latitude AS double precision)), 4326)";

    private final JdbcClient jdbcClient;

    public TelemetryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Devuelve el id del evento, o vacío si ya se había recibido. */
    public Optional<Long> insertIfAbsent(
            UUID organizationId, UUID machineId, UUID deviceId, Instant receivedAt,
            TelemetryPayload payload, String extrasJson) {
        return jdbcClient.sql("""
                INSERT INTO telemetry_events (
                    organization_id, machine_id, device_id, sequence_number, measured_at, received_at, location,
                    altitude_m, gps_accuracy_m, speed_kmh, heading_deg, engine_rpm, engine_temperature_c,
                    engine_load_pct, engine_hours, oil_pressure_bar, battery_voltage, fuel_rate_lph,
                    fuel_level_pct, implement_active, extras)
                VALUES (
                    :organizationId, :machineId, :deviceId, :sequenceNumber, :measuredAt, :receivedAt, %s,
                    :altitudeM, :gpsAccuracyM, :speedKmh, :headingDeg, :engineRpm, :engineTemperatureC,
                    :engineLoadPct, :engineHours, :oilPressureBar, :batteryVoltage, :fuelRateLph,
                    :fuelLevelPct, :implementActive, CAST(:extras AS jsonb))
                ON CONFLICT ON CONSTRAINT uk_telemetry_events_natural_key DO NOTHING
                RETURNING id
                """.formatted(POINT))
                .param("organizationId", organizationId)
                .param("machineId", machineId)
                .param("deviceId", deviceId)
                .param("sequenceNumber", payload.sequenceNumber())
                .param("measuredAt", utc(payload.measuredAt()))
                .param("receivedAt", utc(receivedAt))
                .param("longitude", toDouble(payload.longitude()))
                .param("latitude", toDouble(payload.latitude()))
                .param("altitudeM", toDouble(payload.altitudeM()))
                .param("gpsAccuracyM", toDouble(payload.gpsAccuracyM()))
                .param("speedKmh", toDouble(payload.speedKmh()))
                .param("headingDeg", toDouble(payload.headingDeg()))
                .param("engineRpm", toDouble(payload.engineRpm()))
                .param("engineTemperatureC", toDouble(payload.engineTemperatureC()))
                .param("engineLoadPct", toDouble(payload.engineLoadPct()))
                .param("engineHours", toDouble(payload.engineHours()))
                .param("oilPressureBar", toDouble(payload.oilPressureBar()))
                .param("batteryVoltage", toDouble(payload.batteryVoltage()))
                .param("fuelRateLph", toDouble(payload.fuelRateLph()))
                .param("fuelLevelPct", toDouble(payload.fuelLevelPct()))
                .param("implementActive", payload.implementActive())
                .param("extras", extrasJson)
                .query(Long.class)
                .optional();
    }

    /** Solo avanza en el tiempo: un dato atrasado no pisa la última medición ni la última ubicación. */
    public void updateLatestMeasurement(
            UUID organizationId, UUID machineId, long eventId, TelemetryPayload payload) {
        jdbcClient.sql("""
                INSERT INTO machine_status AS current (
                    machine_id, organization_id, last_event_id, last_measured_at, location, location_measured_at)
                SELECT :machineId, :organizationId, :eventId, incoming.measured_at, incoming.location,
                       CASE WHEN incoming.location IS NOT NULL THEN incoming.measured_at END
                FROM (SELECT CAST(:measuredAt AS timestamptz) AS measured_at, %s AS location) AS incoming
                ON CONFLICT (machine_id) DO UPDATE SET
                    last_event_id = CASE
                        WHEN current.last_measured_at IS NULL OR EXCLUDED.last_measured_at >= current.last_measured_at
                        THEN EXCLUDED.last_event_id ELSE current.last_event_id END,
                    last_measured_at = GREATEST(current.last_measured_at, EXCLUDED.last_measured_at),
                    location = CASE
                        WHEN current.location_measured_at IS NULL
                            OR EXCLUDED.location_measured_at >= current.location_measured_at
                        THEN EXCLUDED.location ELSE current.location END,
                    location_measured_at = GREATEST(current.location_measured_at, EXCLUDED.location_measured_at)
                """.formatted(POINT))
                .param("machineId", machineId)
                .param("organizationId", organizationId)
                .param("eventId", eventId)
                .param("measuredAt", utc(payload.measuredAt()))
                .param("longitude", toDouble(payload.longitude()))
                .param("latitude", toDouble(payload.latitude()))
                .update();
    }

    public void updateLastCommunication(UUID organizationId, UUID machineId, Instant receivedAt) {
        jdbcClient.sql("""
                INSERT INTO machine_status AS current (machine_id, organization_id, last_communication_at)
                VALUES (:machineId, :organizationId, :receivedAt)
                ON CONFLICT (machine_id) DO UPDATE SET
                    last_communication_at = GREATEST(current.last_communication_at, EXCLUDED.last_communication_at)
                """)
                .param("machineId", machineId)
                .param("organizationId", organizationId)
                .param("receivedAt", utc(receivedAt))
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static Double toDouble(BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }
}
