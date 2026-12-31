package com.agrometry.telemetry;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.telemetry.service.ConnectivityMonitor;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class MachineStatusIntegrationTest extends TelemetryIntegrationTest {

    private static final double INSIDE_LATITUDE = -32.005;
    private static final double INSIDE_LONGITUDE = -63.995;

    @Autowired
    private ConnectivityMonitor connectivityMonitor;

    @Test
    @DisplayName("Consultar telemetría o estado de otra organización devuelve 404 y no aparece en el resumen")
    void foreignTelemetryIsNotFound() throws Exception {
        // Arrange
        String ownerToken = registerAdminToken();
        String machineId = machineWithDevice(ownerToken);
        handle(topic(organizationIdOf(ownerToken), "AGM-0001"), moving(1, NOW, INSIDE_LATITUDE));
        String strangerToken = registerAdminToken();

        // Act
        ResultActions foreignHistory = getAs(strangerToken, "/api/machines/" + machineId + "/telemetry");
        ResultActions foreignStatus = getAs(strangerToken, "/api/machines/" + machineId + "/status");
        ResultActions foreignOverview = getAs(strangerToken, "/api/fleet/overview");

        // Assert
        foreignHistory.andExpect(status().isNotFound());
        foreignStatus.andExpect(status().isNotFound());
        foreignOverview.andExpect(status().isOk()).andExpect(jsonPath("$.machines", hasSize(0)));
        getAs(ownerToken, "/api/machines/" + machineId + "/telemetry")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].extras.hydraulicPressureBar").value(180));
    }

    @Test
    @DisplayName("Sin sensor de implemento, trabaja solo si está dentro de un lote propio según PostGIS")
    void statusDependsOnOwnField() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String machineId = machineWithDevice(token);
        String topic = topic(organizationIdOf(token), "AGM-0001");
        createFieldAroundInsidePoint(registerAdminToken());

        // Act
        handle(topic, moving(1, NOW.minusSeconds(30), INSIDE_LATITUDE));
        createFieldAroundInsidePoint(token);
        handle(topic, moving(2, NOW.minusSeconds(20), INSIDE_LATITUDE));
        handle(topic, moving(3, NOW.minusSeconds(10), -32.100));

        // Assert: el historial va del más reciente al más antiguo.
        getAs(token, "/api/machines/" + machineId + "/telemetry")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].operationalStatus").value("EN_TRANSPORTE"))
                .andExpect(jsonPath("$.content[1].operationalStatus").value("TRABAJANDO"))
                .andExpect(jsonPath("$.content[2].operationalStatus").value("EN_TRANSPORTE"));
    }

    @Test
    @DisplayName("Superado el umbral pasa a SIN_COMUNICACION conservando ubicación y estado, y después se recupera")
    void silentMachineGoesOfflineAndRecovers() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String machineId = machineWithDevice(token);
        String topic = topic(organizationIdOf(token), "AGM-0001");
        handle(topic, working(1, NOW.minus(Duration.ofMinutes(40))));

        // Act y Assert: justo antes del umbral sigue en línea.
        setLastCommunication(machineId, Instant.now().minus(Duration.ofMinutes(29)));
        connectivityMonitor.markSilentMachinesAsOffline();
        getStatus(token, machineId).andExpect(jsonPath("$.connectivity").value("EN_LINEA"));

        // Act y Assert: superado el umbral pierde la conectividad y nada más.
        setLastCommunication(machineId, Instant.now().minus(Duration.ofMinutes(31)));
        connectivityMonitor.markSilentMachinesAsOffline();
        getStatus(token, machineId)
                .andExpect(jsonPath("$.connectivity").value("SIN_COMUNICACION"))
                .andExpect(jsonPath("$.operationalStatus").value("TRABAJANDO"))
                .andExpect(jsonPath("$.location.latitude").value(INSIDE_LATITUDE))
                .andExpect(jsonPath("$.location.longitude").value(INSIDE_LONGITUDE));
        getAs(token, "/api/fleet/overview")
                .andExpect(jsonPath("$.byConnectivity.SIN_COMUNICACION").value(1))
                .andExpect(jsonPath("$.byConnectivity.EN_LINEA").value(0))
                .andExpect(jsonPath("$.byOperationalStatus.TRABAJANDO").value(1));

        // Act y Assert: el siguiente mensaje la recupera.
        handle(topic, working(2, NOW));
        getStatus(token, machineId).andExpect(jsonPath("$.connectivity").value("EN_LINEA"));
    }

    @Test
    @DisplayName("Un dato atrasado o sin sensores no cambia el estado operativo actual")
    void lateOrIncompleteMessageKeepsCurrentStatus() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String machineId = machineWithDevice(token);
        String topic = topic(organizationIdOf(token), "AGM-0001");
        handle(topic, working(10, NOW.minusSeconds(60)));

        // Act
        handle(topic, """
                {"sequenceNumber": 5, "measuredAt": "%s", "speedKmh": 0, "engineRpm": 0}
                """.formatted(NOW.minus(Duration.ofMinutes(20))));
        handle(topic, """
                {"sequenceNumber": 11, "measuredAt": "%s", "batteryVoltage": 12.6}
                """.formatted(NOW));

        // Assert
        getStatus(token, machineId)
                .andExpect(jsonPath("$.operationalStatus").value("TRABAJANDO"))
                .andExpect(jsonPath("$.lastMeasurement.sequenceNumber").value(11))
                .andExpect(jsonPath("$.lastMeasurement.operationalStatus").value(nullValue()));
    }

    private String machineWithDevice(String token) throws Exception {
        String machineId = createMachine(token, "TRACTOR-001");
        installDevice(token, machineId, createDevice(token, "AGM-0001"), NOW.minus(Duration.ofHours(1)));
        return machineId;
    }

    private void createFieldAroundInsidePoint(String token) throws Exception {
        String clientId = read(mockMvc.perform(authorized(json(post("/api/clients"), """
                {"name": "Estancia La Norteña"}
                """), token)).andExpect(status().isCreated()), "$.id");
        String establishmentId = read(mockMvc.perform(authorized(json(post("/api/establishments"), """
                {"clientId": "%s", "name": "Campo Norte"}
                """.formatted(clientId)), token)).andExpect(status().isCreated()), "$.id");
        mockMvc.perform(authorized(json(post("/api/fields"), """
                {"establishmentId": "%s", "name": "Lote 1", "boundary": {"type": "Polygon", "coordinates": [[
                  [-64.00, -32.01], [-63.99, -32.01], [-63.99, -32.00], [-64.00, -32.00], [-64.00, -32.01]]]}}
                """.formatted(establishmentId)), token)).andExpect(status().isCreated());
    }

    private static String moving(long sequenceNumber, Instant measuredAt, double latitude) {
        return """
                {"sequenceNumber": %d, "measuredAt": "%s", "latitude": %s, "longitude": %s, "speedKmh": 8.2,
                 "engineRpm": 2000, "extras": {"hydraulicPressureBar": 180}}
                """.formatted(sequenceNumber, measuredAt, latitude, INSIDE_LONGITUDE);
    }

    private static String working(long sequenceNumber, Instant measuredAt) {
        return """
                {"sequenceNumber": %d, "measuredAt": "%s", "latitude": %s, "longitude": %s, "speedKmh": 8.2,
                 "engineRpm": 2000, "implementActive": true}
                """.formatted(sequenceNumber, measuredAt, INSIDE_LATITUDE, INSIDE_LONGITUDE);
    }

    private ResultActions getAs(String token, String path) throws Exception {
        return mockMvc.perform(authorized(get(path), token));
    }

    private ResultActions getStatus(String token, String machineId) throws Exception {
        return getAs(token, "/api/machines/" + machineId + "/status").andExpect(status().isOk());
    }

    private void setLastCommunication(String machineId, Instant instant) {
        jdbcTemplate.update("UPDATE machine_status SET last_communication_at = ? WHERE machine_id = ?::uuid",
                Timestamp.from(instant), machineId);
    }
}
