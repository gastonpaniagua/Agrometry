package com.agrometry.alerts;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.telemetry.TelemetryIntegrationTest;
import com.agrometry.telemetry.service.ConnectivityMonitor;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class AlertIntegrationTest extends TelemetryIntegrationTest {

    private static final String SERIAL = "AGM-0001";

    @Autowired
    private ConnectivityMonitor connectivityMonitor;

    private Instant now;
    private String token;
    private String machineId;
    private String topic;
    private long sequenceNumber;

    @BeforeEach
    void setUpMachine() throws Exception {
        // No en la declaración: se evaluaría antes de que arranque Spring y las lecturas nacerían viejas.
        now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        token = registerAdminToken();
        machineId = createMachine(token, "TRACTOR-001");
        installDevice(token, machineId, createDevice(token, SERIAL), now.minus(Duration.ofHours(4)));
        topic = topic(organizationIdOf(token), SERIAL);
    }

    @Test
    @DisplayName("Una condición sostenida crea una alerta; una lectura aislada o interrumpida, no")
    void onlySustainedConditionRaisesAlert() throws Exception {
        // Act y Assert: un pico aislado.
        temperature(240, 112);
        temperature(210, 90);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));

        // Act y Assert: dos lecturas altas separadas por un hueco sin datos no prueban continuidad.
        temperature(200, 110);
        temperature(70, 110);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));

        // Act y Assert: se cumple la duración mínima de 60 segundos.
        temperature(40, 111);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));
        temperature(10, 110);
        activeAlerts(token)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].machineCode").value("TRACTOR-001"))
                .andExpect(jsonPath("$.content[0].type").value("TEMPERATURA_MOTOR"))
                .andExpect(jsonPath("$.content[0].severity").value("CRITICA"))
                .andExpect(jsonPath("$.content[0].threshold").value(105.0))
                .andExpect(jsonPath("$.content[0].extremeValue").value(111))
                .andExpect(jsonPath("$.content[0].startedAt").value(now.minusSeconds(70).toString()));
    }

    @Test
    @DisplayName("Una condición que continúa actualiza la misma alerta, que se resuelve al normalizarse")
    void ongoingConditionUpdatesSameAlertUntilItRecovers() throws Exception {
        // Arrange
        temperature(240, 108);
        fuel(239, 12);
        temperature(180, 109);
        fuel(179, 10);

        // Act
        temperature(150, 118);
        fuel(149, 8);
        temperature(130, 107);
        fuel(129, 9);

        // Assert: una por tipo, con el máximo o el mínimo según corresponda. La crítica va primero.
        activeAlerts(token)
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].type").value("TEMPERATURA_MOTOR"))
                .andExpect(jsonPath("$.content[0].extremeValue").value(118))
                .andExpect(jsonPath("$.content[0].lastDetectedAt").value(now.minusSeconds(130).toString()))
                .andExpect(jsonPath("$.content[1].type").value("COMBUSTIBLE_BAJO"))
                .andExpect(jsonPath("$.content[1].extremeValue").value(8));

        // Act y Assert: una lectura normal no alcanza para cerrarla.
        temperature(100, 95);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(2)));
        temperature(40, 94);
        activeAlerts(token)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].type").value("COMBUSTIBLE_BAJO"));
        getAs(token, "/api/alerts?status=RESUELTA")
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].resolvedAt").value(now.minusSeconds(40).toString()))
                .andExpect(jsonPath("$.content[0].resolvedByName").value(nullValue()));
    }

    @Test
    @DisplayName("Los datos atrasados o duplicados no crean ni resuelven alertas")
    void lateOrDuplicatedDataDoesNotAffectAlerts() throws Exception {
        // Act y Assert: datos viejos reenviados en orden; cada uno es el más nuevo hasta ese momento.
        temperature(7_200, 115);
        temperature(7_140, 115);
        temperature(7_080, 115);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));

        // Act y Assert: la repetición de una misma lectura no suma duración.
        temperature(200, 112);
        String duplicated = temperatureMessage(150, 112);
        handle(topic, duplicated);
        handle(topic, duplicated);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));
        temperature(100, 112);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(1)));

        // Act y Assert: lecturas normales pero atrasadas no la cierran.
        temperature(190, 90);
        temperature(110, 90);
        activeAlerts(token)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].lastDetectedAt").value(now.minusSeconds(100).toString()));
    }

    @Test
    @DisplayName("Una máquina sin comunicación genera una sola alerta, que se resuelve cuando vuelve a transmitir")
    void silentMachineRaisesSingleAlertUntilItReports() throws Exception {
        // Arrange
        temperature(10, 90);
        jdbcTemplate.update("UPDATE machine_status SET last_communication_at = ? WHERE machine_id = ?::uuid",
                Timestamp.from(now.minus(Duration.ofMinutes(31))), machineId);

        // Act
        connectivityMonitor.markSilentMachinesAsOffline();
        connectivityMonitor.markSilentMachinesAsOffline();

        // Assert
        activeAlerts(token)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].type").value("SIN_COMUNICACION"))
                .andExpect(jsonPath("$.content[0].extremeValue").value(nullValue()))
                .andExpect(jsonPath("$.content[0].startedAt")
                        .value(now.minus(Duration.ofMinutes(31)).toString()));

        // Act y Assert: aunque el dato sea viejo, prueba que volvió la señal.
        temperature(1_200, 90);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    @DisplayName("La regla de una máquina tiene prioridad sobre la general, y al quitarla vuelve la general")
    void machineRuleOverridesOrganizationRule() throws Exception {
        // Arrange
        updateRule(token, "TEMPERATURA_MOTOR", null, 95, true).andExpect(status().isOk());
        updateRule(token, "TEMPERATURA_MOTOR", machineId, 120, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("MAQUINA"));

        // Act y Assert: 110 °C supera la general, pero no la de esta máquina.
        temperature(200, 110);
        temperature(130, 110);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));

        // Act y Assert
        mockMvc.perform(authorized(delete("/api/alert-rules/TEMPERATURA_MOTOR").param("machineId", machineId), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("ORGANIZACION"))
                .andExpect(jsonPath("$.threshold").value(95.0));
        temperature(100, 110);
        temperature(30, 110);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(1)));

        // Act y Assert: desactivar la regla cierra la alerta, porque ya nadie la evaluaría.
        updateRule(token, "TEMPERATURA_MOTOR", null, 95, false).andExpect(status().isOk());
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    @DisplayName("La presión de aceite baja solo es una falla con el motor encendido")
    void oilPressureIsIgnoredWithEngineOff() throws Exception {
        // Act y Assert
        oilPressure(200, 0, 0);
        oilPressure(170, 0, 0);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));

        // Act y Assert
        oilPressure(60, 0.4, 1800);
        oilPressure(45, 0.3, 1800);
        activeAlerts(token)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].type").value("PRESION_ACEITE"));
    }

    @Test
    @DisplayName("Resolver a mano registra al responsable y exige otra vez la duración para volver a avisar")
    void manualResolutionRestartsDuration() throws Exception {
        // Arrange
        temperature(240, 110);
        temperature(180, 110);
        String alertId = read(activeAlerts(token), "$.content[0].id");

        // Act
        ResultActions resolved = resolve(token, alertId);
        ResultActions repeated = resolve(token, alertId);

        // Assert
        resolved.andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESUELTA"))
                .andExpect(jsonPath("$.resolvedByName").value("Ana Admin"));
        repeated.andExpect(status().isConflict());
        temperature(150, 110);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(0)));
        temperature(90, 110);
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    @DisplayName("Las alertas y reglas de otra organización devuelven 404")
    void foreignAlertsAreNotFound() throws Exception {
        // Arrange
        temperature(240, 110);
        temperature(180, 110);
        String alertId = read(activeAlerts(token), "$.content[0].id");
        String strangerToken = registerAdminToken();

        // Act
        ResultActions foreignList = getAs(strangerToken, "/api/alerts");
        ResultActions foreignMachine = getAs(strangerToken, "/api/alerts?machineId=" + machineId);
        ResultActions foreignResolve = resolve(strangerToken, alertId);
        ResultActions foreignRules = getAs(strangerToken, "/api/alert-rules?machineId=" + machineId);
        ResultActions foreignUpdate = updateRule(strangerToken, "TEMPERATURA_MOTOR", machineId, 200, false);

        // Assert
        foreignList.andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(0)));
        foreignMachine.andExpect(status().isNotFound());
        foreignResolve.andExpect(status().isNotFound());
        foreignRules.andExpect(status().isNotFound());
        foreignUpdate.andExpect(status().isNotFound());
        activeAlerts(token).andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    @DisplayName("Un operador consulta alertas pero no las resuelve; un técnico las resuelve pero no cambia reglas")
    void permissionsDependOnRole() throws Exception {
        // Arrange
        temperature(240, 110);
        temperature(180, 110);
        String alertId = read(activeAlerts(token), "$.content[0].id");
        String operatorToken = tokenFor("OPERATOR");
        String technicianToken = tokenFor("TECHNICIAN");

        // Act
        ResultActions operatorList = activeAlerts(operatorToken);
        ResultActions operatorResolve = resolve(operatorToken, alertId);
        ResultActions operatorRule = updateRule(operatorToken, "TEMPERATURA_MOTOR", null, 200, true);
        ResultActions technicianRule = updateRule(technicianToken, "TEMPERATURA_MOTOR", null, 200, true);
        ResultActions technicianResolve = resolve(technicianToken, alertId);

        // Assert
        operatorList.andExpect(jsonPath("$.content", hasSize(1)));
        operatorResolve.andExpect(status().isForbidden());
        operatorRule.andExpect(status().isForbidden());
        technicianRule.andExpect(status().isForbidden());
        technicianResolve.andExpect(status().isOk());
    }

    private void temperature(long secondsAgo, double celsius) {
        handle(topic, temperatureMessage(secondsAgo, celsius));
    }

    private String temperatureMessage(long secondsAgo, double celsius) {
        return message(secondsAgo, "\"engineTemperatureC\": " + celsius);
    }

    private void fuel(long secondsAgo, double percentage) {
        handle(topic, message(secondsAgo, "\"fuelLevelPct\": " + percentage));
    }

    private void oilPressure(long secondsAgo, double bar, int rpm) {
        handle(topic, message(secondsAgo, "\"oilPressureBar\": " + bar + ", \"engineRpm\": " + rpm));
    }

    private String message(long secondsAgo, String measurements) {
        return """
                {"sequenceNumber": %d, "measuredAt": "%s", %s}
                """.formatted(++sequenceNumber, now.minusSeconds(secondsAgo), measurements);
    }

    private String tokenFor(String role) throws Exception {
        String email = uniqueEmail();
        createUser(token, email, role).andExpect(status().isCreated());
        return read(login(email, PASSWORD).andExpect(status().isOk()), "$.accessToken");
    }

    private ResultActions activeAlerts(String userToken) throws Exception {
        return getAs(userToken, "/api/alerts?status=ACTIVA").andExpect(status().isOk());
    }

    private ResultActions getAs(String userToken, String path) throws Exception {
        return mockMvc.perform(authorized(get(path), userToken));
    }

    private ResultActions resolve(String userToken, String alertId) throws Exception {
        return mockMvc.perform(authorized(patch("/api/alerts/{id}/resolve", alertId), userToken));
    }

    private ResultActions updateRule(
            String userToken, String type, String ruleMachineId, int threshold, boolean enabled) throws Exception {
        var request = put("/api/alert-rules/{type}", type);
        if (ruleMachineId != null) {
            request.param("machineId", ruleMachineId);
        }
        return mockMvc.perform(authorized(json(request, """
                {"threshold": %d, "minDurationSeconds": 60, "severity": "CRITICA", "enabled": %s}
                """.formatted(threshold, enabled)), userToken));
    }
}
