package com.agrometry.maintenance;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.common.time.BusinessTimeProperties;
import com.agrometry.maintenance.service.MaintenanceMonitor;
import com.agrometry.telemetry.TelemetryIntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** La máquina se crea con 100 horas cargadas a mano. */
class MaintenanceIntegrationTest extends TelemetryIntegrationTest {

    private static final String SERIAL = "AGM-0001";

    @Autowired
    private MaintenanceMonitor maintenanceMonitor;

    @Autowired
    private BusinessTimeProperties timeProperties;

    private Instant now;
    private LocalDate today;
    private String token;
    private String machineId;
    private String topic;
    private long sequenceNumber;

    @BeforeEach
    void setUpMachine() throws Exception {
        now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        today = timeProperties.today();
        token = registerAdminToken();
        machineId = createMachine(token, "TRACTOR-001");
        installDevice(token, machineId, createDevice(token, SERIAL), now.minus(Duration.ofHours(4)));
        topic = topic(organizationIdOf(token), SERIAL);
    }

    @Test
    @DisplayName("Un plan por horas pasa a próximo y vencido con el horómetro; el servicio lo reinicia y cierra su alerta")
    void hourlyPlanBecomesDueAndServiceRestartsIt() throws Exception {
        // Arrange
        String planId = createPlan(token, machineId, "\"intervalHours\": 50");

        // Act y Assert: al día, con las horas cargadas a mano.
        maintenanceMonitor.checkPlans();
        plans(token)
                .andExpect(jsonPath("$[0].status").value("AL_DIA"))
                .andExpect(jsonPath("$[0].currentHours").value(100.0))
                .andExpect(jsonPath("$[0].remainingHours").value(50.0));
        activeAlerts().andExpect(jsonPath("$.content", hasSize(0)));

        // Act y Assert: próximo. Repetir la revisión no duplica la alerta.
        engineHours(300, 144);
        maintenanceMonitor.checkPlans();
        maintenanceMonitor.checkPlans();
        plans(token)
                .andExpect(jsonPath("$[0].status").value("PROXIMO"))
                .andExpect(jsonPath("$[0].remainingHours").value(6.0));
        String alertId = read(activeAlerts()
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].type").value("MANTENIMIENTO"))
                .andExpect(jsonPath("$.content[0].maintenancePlanName").value("Aceite de motor"))
                .andExpect(jsonPath("$.content[0].severity").value("ADVERTENCIA")), "$.content[0].id");

        // Act y Assert: vencido. Es la misma alerta, y un horómetro atrasado no hace retroceder las horas.
        engineHours(100, 163);
        engineHours(200, 150);
        maintenanceMonitor.checkPlans();
        plans(token)
                .andExpect(jsonPath("$[0].status").value("VENCIDO"))
                .andExpect(jsonPath("$[0].remainingHours").value(-13.0));
        activeAlerts()
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(alertId))
                .andExpect(jsonPath("$.content[0].severity").value("CRITICA"));

        // Act y Assert: a mano no se cierra, porque el servicio sigue sin hacerse.
        mockMvc.perform(authorized(patch("/api/alerts/{id}/resolve", alertId), token)).andExpect(status().isConflict());

        // Act
        ResultActions service = createRecord(token, machineId, planId, today, 163);

        // Assert
        service.andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("PREVENTIVO"))
                .andExpect(jsonPath("$.description").value("Aceite de motor"))
                .andExpect(jsonPath("$.cost").value(385000.5))
                .andExpect(jsonPath("$.currency").value("ARS"));
        maintenanceMonitor.checkPlans();
        plans(token)
                .andExpect(jsonPath("$[0].status").value("AL_DIA"))
                .andExpect(jsonPath("$[0].remainingHours").value(50.0));
        activeAlerts().andExpect(jsonPath("$.content", hasSize(0)));
        getAs(token, "/api/alerts?status=RESUELTA")
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].resolvedByName").value("Ana Admin"));
    }

    @Test
    @DisplayName("Un plan por fecha vence por los días aunque le sobren horas, y un servicio viejo no lo reinicia")
    void datedPlanBecomesDueByWhicheverComesFirst() throws Exception {
        // Arrange
        String upcoming = createPlan(token, machineId, """
                "intervalDays": 180, "lastServiceDate": "%s\"""".formatted(today.minusDays(163)));
        String overdue = createPlan(token, machineId, """
                "intervalHours": 250, "intervalDays": 30, "lastServiceDate": "%s\"""".formatted(today.minusDays(30)));

        // Act y Assert: cada plan tiene su alerta, desde que se crea.
        plans(token)
                .andExpect(jsonPath("$[0].id").value(overdue))
                .andExpect(jsonPath("$[0].status").value("VENCIDO"))
                .andExpect(jsonPath("$[0].dueBy").value("DIAS"))
                .andExpect(jsonPath("$[0].dueDate").value(today.toString()))
                .andExpect(jsonPath("$[1].id").value(upcoming))
                .andExpect(jsonPath("$[1].status").value("PROXIMO"))
                .andExpect(jsonPath("$[1].remainingDays").value(17));
        activeAlerts().andExpect(jsonPath("$.content", hasSize(2)));

        // Act y Assert
        createRecord(token, machineId, overdue, today.minusDays(60), 90).andExpect(status().isCreated());
        activeAlerts().andExpect(jsonPath("$.content", hasSize(2)));

        // Act y Assert: solo se cierra la del plan cumplido.
        createRecord(token, machineId, overdue, today, 100).andExpect(status().isCreated());
        activeAlerts()
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].severity").value("ADVERTENCIA"));

        // Act y Assert: dar de baja un plan también cierra su alerta.
        updatePlan(token, upcoming, false).andExpect(status().isOk());
        activeAlerts().andExpect(jsonPath("$.content", hasSize(0)));
        plans(token).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @DisplayName("Se rechazan planes sin intervalo, servicios futuros, reparaciones sin describir y planes de otra máquina")
    void invalidMaintenanceIsRejected() throws Exception {
        // Arrange
        String planId = createPlan(token, machineId, "\"intervalHours\": 50");
        String otherMachineId = createMachine(token, "TRACTOR-002");

        // Act
        ResultActions withoutInterval = postPlan(token, machineId, "\"intervalHours\": null");
        ResultActions future = createRecord(token, machineId, planId, today.plusDays(1), 100);
        ResultActions undescribed = createRecord(token, machineId, null, today, 100);
        ResultActions otherMachine = createRecord(token, otherMachineId, planId, today, 100);

        // Assert
        withoutInterval.andExpect(status().isBadRequest());
        future.andExpect(status().isBadRequest());
        undescribed.andExpect(status().isBadRequest());
        otherMachine.andExpect(status().isBadRequest());
        getAs(token, "/api/maintenance/records").andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    @DisplayName("Los planes y servicios de otra organización devuelven 404")
    void foreignMaintenanceIsNotFound() throws Exception {
        // Arrange
        String planId = createPlan(token, machineId, "\"intervalHours\": 50");
        createRecord(token, machineId, planId, today, 100).andExpect(status().isCreated());
        String strangerToken = registerAdminToken();
        String strangerMachineId = createMachine(strangerToken, "TRACTOR-001");

        // Act
        ResultActions foreignPlans = plans(strangerToken);
        ResultActions foreignRecords = getAs(strangerToken, "/api/maintenance/records");
        ResultActions machinePlans = getAs(strangerToken, "/api/maintenance/plans?machineId=" + machineId);
        ResultActions machineRecords = getAs(strangerToken, "/api/maintenance/records?machineId=" + machineId);
        ResultActions foreignCreate = postPlan(strangerToken, machineId, "\"intervalHours\": 50");
        ResultActions foreignUpdate = updatePlan(strangerToken, planId, false);
        ResultActions foreignMachineRecord = createRecord(strangerToken, machineId, planId, today, 100);
        ResultActions foreignPlanRecord = createRecord(strangerToken, strangerMachineId, planId, today, 100);

        // Assert
        foreignPlans.andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        foreignRecords.andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(0)));
        machinePlans.andExpect(status().isNotFound());
        machineRecords.andExpect(status().isNotFound());
        foreignCreate.andExpect(status().isNotFound());
        foreignUpdate.andExpect(status().isNotFound());
        foreignMachineRecord.andExpect(status().isNotFound());
        foreignPlanRecord.andExpect(status().isNotFound());
        plans(token).andExpect(jsonPath("$[0].active").value(true));
    }

    @Test
    @DisplayName("Un operador consulta el mantenimiento pero no lo modifica; un técnico sí")
    void permissionsDependOnRole() throws Exception {
        // Arrange
        String planId = createPlan(token, machineId, "\"intervalHours\": 50");
        String operatorToken = tokenFor("OPERATOR");
        String technicianToken = tokenFor("TECHNICIAN");

        // Act
        ResultActions operatorPlans = plans(operatorToken);
        ResultActions operatorRecords = getAs(operatorToken, "/api/maintenance/records?machineId=" + machineId);
        ResultActions operatorCreate = postPlan(operatorToken, machineId, "\"intervalHours\": 50");
        ResultActions operatorUpdate = updatePlan(operatorToken, planId, false);
        ResultActions operatorRecord = createRecord(operatorToken, machineId, planId, today, 100);
        ResultActions technicianUpdate = updatePlan(technicianToken, planId, true);
        ResultActions technicianRecord = createRecord(technicianToken, machineId, planId, today, 100);

        // Assert
        operatorPlans.andExpect(jsonPath("$", hasSize(1)));
        operatorRecords.andExpect(status().isOk());
        operatorCreate.andExpect(status().isForbidden());
        operatorUpdate.andExpect(status().isForbidden());
        operatorRecord.andExpect(status().isForbidden());
        technicianUpdate.andExpect(status().isOk());
        technicianRecord.andExpect(status().isCreated());
    }

    private void engineHours(long secondsAgo, double hours) {
        handle(topic, """
                {"sequenceNumber": %d, "measuredAt": "%s", "engineHours": %s}
                """.formatted(++sequenceNumber, now.minusSeconds(secondsAgo), hours));
    }

    private String createPlan(String userToken, String planMachineId, String schedule) throws Exception {
        return read(postPlan(userToken, planMachineId, schedule).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions postPlan(String userToken, String planMachineId, String schedule) throws Exception {
        return mockMvc.perform(authorized(json(post("/api/maintenance/plans"), """
                {"machineId": "%s", "name": "Aceite de motor", %s}
                """.formatted(planMachineId, schedule)), userToken));
    }

    private ResultActions updatePlan(String userToken, String planId, boolean active) throws Exception {
        return mockMvc.perform(authorized(json(put("/api/maintenance/plans/{id}", planId), """
                {"name": "Aceite de motor", "intervalHours": 50, "active": %s}
                """.formatted(active)), userToken));
    }

    private ResultActions createRecord(
            String userToken, String recordMachineId, String planId, LocalDate date, double hours) throws Exception {
        return mockMvc.perform(authorized(json(post("/api/maintenance/records"), """
                {"machineId": "%s", "planId": %s, "serviceDate": "%s", "engineHours": %s,
                 "cost": 385000.50, "currency": "ARS"}
                """.formatted(recordMachineId, planId == null ? null : "\"" + planId + "\"", date, hours)), userToken));
    }

    private ResultActions plans(String userToken) throws Exception {
        return getAs(userToken, "/api/maintenance/plans").andExpect(status().isOk());
    }

    private ResultActions activeAlerts() throws Exception {
        return getAs(token, "/api/alerts?status=ACTIVA").andExpect(status().isOk());
    }

    private ResultActions getAs(String userToken, String path) throws Exception {
        return mockMvc.perform(authorized(get(path), userToken));
    }

    private String tokenFor(String role) throws Exception {
        String email = uniqueEmail();
        createUser(token, email, role).andExpect(status().isCreated());
        return read(login(email, PASSWORD).andExpect(status().isOk()), "$.accessToken");
    }
}
