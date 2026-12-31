package com.agrometry.telemetry;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class TelemetryRangeIntegrationTest extends TelemetryIntegrationTest {

    private static final Instant FROM = NOW.minus(Duration.ofHours(1));

    private String token;
    private String machineId;
    private String topic;

    @BeforeEach
    void createMachineWithDevice() throws Exception {
        token = registerAdminToken();
        machineId = createMachine(token, "TRACTOR-001");
        installDevice(token, machineId, createDevice(token, "AGM-0001"), NOW.minus(Duration.ofDays(2)));
        topic = topic(organizationIdOf(token), "AGM-0001");
    }

    @Test
    @DisplayName("El recorrido sale en orden cronológico aunque un dato llegue atrasado, y se corta donde faltan datos")
    void trackIsChronologicalAndSplitByGaps() throws Exception {
        // Arrange
        handle(topic, located(1, FROM.plusSeconds(60), 1));
        handle(topic, located(3, FROM.plusSeconds(180), 3));
        handle(topic, located(4, FROM.plusSeconds(181 + 300), 4));
        handle(topic, located(2, FROM.plusSeconds(120), 2));

        // Act
        ResultActions track = getRange(token, "track", FROM, NOW);

        // Assert
        track.andExpect(status().isOk())
                .andExpect(jsonPath("$[*].speedKmh", contains(1.0, 2.0, 3.0, 4.0)))
                .andExpect(jsonPath("$[*].segment", contains(0, 0, 0, 1)));
    }

    @Test
    @DisplayName("Un período con muchos eventos respeta el máximo de puntos y conserva el primero y el último")
    void trackIsLimited() throws Exception {
        // Arrange
        insertEventsEverySecond(3_600);

        // Act
        ResultActions track = getRange(token, "track", FROM, NOW);

        // Assert: 3600 eventos reducidos a uno de cada dos, más el último.
        track.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1_801)))
                .andExpect(jsonPath("$[0].speedKmh").value(0.0))
                .andExpect(jsonPath("$[1800].speedKmh").value(3_599.0));
    }

    @Test
    @DisplayName("La serie promedia por intervalo, conserva la temperatura máxima y deja en null los sensores ausentes")
    void seriesAggregatesByInterval() throws Exception {
        // Arrange
        handle(topic, engine(1, FROM.plusSeconds(1), 80, 1_000));
        handle(topic, engine(2, FROM.plusSeconds(5), 110, 2_000));
        handle(topic, engine(3, FROM.plusSeconds(12), 90, 1_800));

        // Act
        ResultActions series = getRange(token, "telemetry/series", FROM, NOW);

        // Assert: una hora en 300 puntos da intervalos de 12 segundos.
        series.andExpect(status().isOk())
                .andExpect(jsonPath("$.intervalSeconds").value(12))
                .andExpect(jsonPath("$.points", hasSize(2)))
                .andExpect(jsonPath("$.points[0].engineTemperatureC").value(95.0))
                .andExpect(jsonPath("$.points[0].maxEngineTemperatureC").value(110.0))
                .andExpect(jsonPath("$.points[0].engineRpm").value(1_500.0))
                .andExpect(jsonPath("$.points[0].fuelLevelPct").value(nullValue()))
                .andExpect(jsonPath("$.points[1].engineTemperatureC").value(90.0));
    }

    @Test
    @DisplayName("Pedir el recorrido o la serie de una máquina de otra organización devuelve 404")
    void foreignMachineIsNotFound() throws Exception {
        // Arrange
        handle(topic, located(1, FROM.plusSeconds(60), 1));
        String strangerToken = registerAdminToken();

        // Act
        ResultActions track = getRange(strangerToken, "track", FROM, NOW);
        ResultActions series = getRange(strangerToken, "telemetry/series", FROM, NOW);

        // Assert
        track.andExpect(status().isNotFound());
        series.andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Un período invertido o mayor a 24 horas devuelve 400, y uno de 24 horas exactas es válido")
    void invalidRangeIsRejected() throws Exception {
        for (String resource : new String[] {"track", "telemetry/series"}) {
            // Act
            ResultActions inverted = getRange(token, resource, NOW, FROM);
            ResultActions tooLong = getRange(token, resource, NOW.minus(Duration.ofHours(24)).minusMillis(1), NOW);
            ResultActions longest = getRange(token, resource, NOW.minus(Duration.ofHours(24)), NOW);

            // Assert
            inverted.andExpect(status().isBadRequest());
            tooLong.andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("El período no puede superar las 24 horas"));
            longest.andExpect(status().isOk());
        }
    }

    private ResultActions getRange(String requesterToken, String resource, Instant from, Instant to) throws Exception {
        return mockMvc.perform(authorized(get("/api/machines/" + machineId + "/" + resource), requesterToken)
                .param("from", from.toString())
                .param("to", to.toString()));
    }

    /** La velocidad identifica cada punto en las verificaciones. */
    private void insertEventsEverySecond(int count) {
        jdbcTemplate.update("""
                INSERT INTO telemetry_events (organization_id, machine_id, device_id, sequence_number, measured_at,
                                              received_at, location, speed_kmh)
                SELECT i.organization_id, i.machine_id, i.device_id, n, ?::timestamptz + n * INTERVAL '1 second',
                       now(), ST_SetSRID(ST_MakePoint(-64, -32), 4326), n
                FROM device_installations i, generate_series(0, ? - 1) n
                WHERE i.machine_id = ?::uuid
                """, FROM.toString(), count, machineId);
    }

    private static String located(long sequenceNumber, Instant measuredAt, double speedKmh) {
        return """
                {"sequenceNumber": %d, "measuredAt": "%s", "latitude": -32.005, "longitude": -63.995, "speedKmh": %s}
                """.formatted(sequenceNumber, measuredAt, speedKmh);
    }

    private static String engine(long sequenceNumber, Instant measuredAt, double temperatureC, int rpm) {
        return """
                {"sequenceNumber": %d, "measuredAt": "%s", "engineTemperatureC": %s, "engineRpm": %d}
                """.formatted(sequenceNumber, measuredAt, temperatureC, rpm);
    }
}
