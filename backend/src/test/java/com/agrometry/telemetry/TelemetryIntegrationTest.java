package com.agrometry.telemetry;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.IntegrationTest;
import com.agrometry.telemetry.service.TelemetryMessageHandler;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

public abstract class TelemetryIntegrationTest extends IntegrationTest {

    protected static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    @Autowired
    protected TelemetryMessageHandler messageHandler;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    protected static String topic(String organizationId, String serialNumber) {
        return "org/" + organizationId + "/devices/" + serialNumber + "/telemetry";
    }

    protected void handle(String topic, String payload) {
        messageHandler.handle(topic, payload.getBytes(StandardCharsets.UTF_8));
    }

    protected String createMachine(String token, String code) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/machines"), """
                {"code": "%s", "type": "TRACTOR", "brand": "John Deere", "model": "6155M", "engineHours": 100}
                """.formatted(code)), token)).andExpect(status().isCreated()), "$.id");
    }

    protected String createDevice(String token, String serialNumber) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/devices"), """
                {"serialNumber": "%s"}
                """.formatted(serialNumber)), token)).andExpect(status().isCreated()), "$.id");
    }

    protected void installDevice(String token, String machineId, String deviceId, Instant installedAt) throws Exception {
        mockMvc.perform(authorized(json(put("/api/machines/{id}/device", machineId), """
                {"deviceId": "%s"}
                """.formatted(deviceId)), token)).andExpect(status().isOk());
        jdbcTemplate.update("""
                UPDATE device_installations SET installed_at = ? WHERE machine_id = ?::uuid AND removed_at IS NULL
                """, Timestamp.from(installedAt), machineId);
    }
}
