package com.agrometry.telemetry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.IntegrationTest;
import com.agrometry.telemetry.config.MqttProperties;
import com.agrometry.telemetry.mqtt.MqttTelemetrySubscriber;
import com.agrometry.telemetry.service.TelemetryMessageHandler;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class TelemetryIngestionIntegrationTest extends IntegrationTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    @Autowired
    private TelemetryMessageHandler messageHandler;

    @Autowired
    private MqttTelemetrySubscriber subscriber;

    @Autowired
    private MqttProperties mqttProperties;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Un mensaje publicado en un Mosquitto real se guarda y actualiza la última ubicación")
    void messageFromBrokerIsStored() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String machineId = createMachine(token, "TRACTOR-001");
        installDevice(token, machineId, createDevice(token, "AGM-0001"), NOW.minus(Duration.ofHours(1)));
        await().atMost(Duration.ofSeconds(20)).until(subscriber::isSubscribed);

        // Act
        publishAsSimulator(topic(organizationIdOf(token), "AGM-0001"), payload(1, NOW, -32.005, -63.995));

        // Assert
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(countEvents(machineId)).isEqualTo(1));
        assertLastLocation(machineId, NOW, -32.005, -63.995);
        Map<String, Object> event = jdbcTemplate.queryForMap("""
                SELECT engine_rpm, received_at, extras ->> 'hydraulicPressureBar' AS hydraulic
                FROM telemetry_events WHERE machine_id = ?::uuid
                """, machineId);
        assertThat(event).containsEntry("engine_rpm", 2000.0).containsEntry("hydraulic", "180");
        assertThat(((Timestamp) event.get("received_at")).toInstant()).isAfterOrEqualTo(NOW);
    }

    @Test
    @DisplayName("Un mensaje duplicado se guarda una sola vez")
    void duplicatedMessageIsStoredOnce() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String machineId = createMachine(token, "TRACTOR-001");
        installDevice(token, machineId, createDevice(token, "AGM-0001"), NOW.minus(Duration.ofHours(1)));
        String topic = topic(organizationIdOf(token), "AGM-0001");
        String payload = payload(1, NOW, -32.005, -63.995);

        // Act
        handle(topic, payload);
        handle(topic, payload);

        // Assert
        assertThat(countEvents(machineId)).isEqualTo(1);
    }

    @Test
    @DisplayName("Un dato atrasado entra al historial, pero no cambia la última medición ni la ubicación")
    void lateMessageDoesNotOverrideCurrentStatus() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String machineId = createMachine(token, "TRACTOR-001");
        installDevice(token, machineId, createDevice(token, "AGM-0001"), NOW.minus(Duration.ofHours(1)));
        String topic = topic(organizationIdOf(token), "AGM-0001");
        handle(topic, payload(10, NOW, -32.005, -63.995));

        // Act
        handle(topic, payload(5, NOW.minus(Duration.ofMinutes(20)), -32.100, -63.900));

        // Assert
        assertThat(countEvents(machineId)).isEqualTo(2);
        assertLastLocation(machineId, NOW, -32.005, -63.995);
        Long currentSequence = jdbcTemplate.queryForObject("""
                SELECT e.sequence_number FROM machine_status s JOIN telemetry_events e ON e.id = s.last_event_id
                WHERE s.machine_id = ?::uuid
                """, Long.class, machineId);
        assertThat(currentSequence).isEqualTo(10);
    }

    @Test
    @DisplayName("Un dato atrasado de un dispositivo reemplazado se atribuye a la máquina anterior")
    void lateMessageBelongsToPreviousMachine() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String previousMachineId = createMachine(token, "TRACTOR-001");
        String currentMachineId = createMachine(token, "TRACTOR-002");
        String deviceId = createDevice(token, "AGM-0001");
        installDevice(token, previousMachineId, deviceId, NOW.minus(Duration.ofHours(3)));
        moveDevice(token, previousMachineId, currentMachineId, deviceId, NOW.minus(Duration.ofHours(1)));

        // Act
        handle(topic(organizationIdOf(token), "AGM-0001"),
                payload(1, NOW.minus(Duration.ofHours(2)), -32.005, -63.995));

        // Assert
        assertThat(countEvents(previousMachineId)).isEqualTo(1);
        assertThat(countEvents(currentMachineId)).isZero();
        assertThat(lastCommunicationOf(previousMachineId)).isNull();
        assertThat(lastCommunicationOf(currentMachineId)).isNotNull();
    }

    @Test
    @DisplayName("Se descartan mensajes de dispositivos inexistentes, inactivos o de otra organización")
    void messagesFromUnauthorizedDevicesAreDiscarded() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String organizationId = organizationIdOf(token);
        String otherOrganizationId = organizationIdOf(registerAdminToken());
        String machineId = createMachine(token, "TRACTOR-001");
        String deviceId = createDevice(token, "AGM-0001");
        installDevice(token, machineId, deviceId, NOW.minus(Duration.ofHours(1)));
        String payload = payload(1, NOW, -32.005, -63.995);
        long eventsBefore = countAllEvents();

        // Act
        handle(topic(organizationId, "NO-EXISTE"), payload);
        handle(topic(otherOrganizationId, "AGM-0001"), payload);
        jdbcTemplate.update("UPDATE devices SET active = false WHERE id = ?::uuid", deviceId);
        handle(topic(organizationId, "AGM-0001"), payload);

        // Assert
        assertThat(countAllEvents()).isEqualTo(eventsBefore);

        jdbcTemplate.update("UPDATE devices SET active = true WHERE id = ?::uuid", deviceId);
        handle(topic(organizationId, "AGM-0001"), payload);
        assertThat(countEvents(machineId)).as("el mismo mensaje se acepta con el dispositivo activo").isEqualTo(1);
    }

    private static String topic(String organizationId, String serialNumber) {
        return "org/" + organizationId + "/devices/" + serialNumber + "/telemetry";
    }

    private static String payload(long sequenceNumber, Instant measuredAt, double latitude, double longitude) {
        return """
                {"sequenceNumber": %d, "measuredAt": "%s", "latitude": %s, "longitude": %s, "speedKmh": 8.2,
                 "engineRpm": 2000, "extras": {"hydraulicPressureBar": 180}}
                """.formatted(sequenceNumber, measuredAt, latitude, longitude);
    }

    private void handle(String topic, String payload) {
        messageHandler.handle(topic, payload.getBytes(StandardCharsets.UTF_8));
    }

    private void publishAsSimulator(String topic, String payload) throws Exception {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setUserName("agrometry-simulator");
        options.setPassword(MQTT_SIMULATOR_PASSWORD.toCharArray());
        try (MqttClient client = new MqttClient(
                mqttProperties.uri(), "test-" + UUID.randomUUID(), new MemoryPersistence())) {
            client.connect(options);
            client.publish(topic, payload.getBytes(StandardCharsets.UTF_8), 1, false);
            client.disconnect();
        }
    }

    private String createMachine(String token, String code) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/machines"), """
                {"code": "%s", "type": "TRACTOR", "brand": "John Deere", "model": "6155M", "engineHours": 100}
                """.formatted(code)), token)).andExpect(status().isCreated()), "$.id");
    }

    private String createDevice(String token, String serialNumber) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/devices"), """
                {"serialNumber": "%s"}
                """.formatted(serialNumber)), token)).andExpect(status().isCreated()), "$.id");
    }

    private void installDevice(String token, String machineId, String deviceId, Instant installedAt) throws Exception {
        mockMvc.perform(authorized(json(put("/api/machines/{id}/device", machineId), """
                {"deviceId": "%s"}
                """.formatted(deviceId)), token)).andExpect(status().isOk());
        jdbcTemplate.update("""
                UPDATE device_installations SET installed_at = ? WHERE machine_id = ?::uuid AND removed_at IS NULL
                """, Timestamp.from(installedAt), machineId);
    }

    private void moveDevice(String token, String fromMachineId, String toMachineId, String deviceId, Instant movedAt)
            throws Exception {
        jdbcTemplate.update("""
                UPDATE device_installations SET removed_at = ? WHERE machine_id = ?::uuid AND removed_at IS NULL
                """, Timestamp.from(movedAt), fromMachineId);
        installDevice(token, toMachineId, deviceId, movedAt);
    }

    private long countEvents(String machineId) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM telemetry_events WHERE machine_id = ?::uuid", Long.class, machineId);
    }

    private long countAllEvents() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM telemetry_events", Long.class);
    }

    private Timestamp lastCommunicationOf(String machineId) {
        return jdbcTemplate.queryForObject(
                "SELECT max(last_communication_at) FROM machine_status WHERE machine_id = ?::uuid",
                Timestamp.class, machineId);
    }

    private void assertLastLocation(String machineId, Instant measuredAt, double latitude, double longitude) {
        Map<String, Object> current = jdbcTemplate.queryForMap("""
                SELECT last_measured_at, ST_Y(location) AS latitude, ST_X(location) AS longitude
                FROM machine_status WHERE machine_id = ?::uuid
                """, machineId);
        assertThat(((Timestamp) current.get("last_measured_at")).toInstant()).isEqualTo(measuredAt);
        assertThat((Double) current.get("latitude")).isCloseTo(latitude, within(1e-9));
        assertThat((Double) current.get("longitude")).isCloseTo(longitude, within(1e-9));
    }
}
