package com.agrometry.operations;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.telemetry.TelemetryIntegrationTest;
import java.time.Duration;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;

/** El lote mide 1000 m de este a oeste y 500 m de norte a sur, o sea 50 ha. La máquina trabaja a 10 m de ancho. */
public abstract class FieldWorkIntegrationTest extends TelemetryIntegrationTest {

    private static final double WEST = -64.0;
    private static final double SOUTH = -32.0;
    private static final double METERS_PER_DEGREE_LONGITUDE = 94_492;
    private static final double METERS_PER_DEGREE_LATITUDE = 110_879;

    protected String token;
    protected String establishmentId;
    protected String fieldId;
    protected String operatorId;
    protected String machineId;
    protected String topic;

    @BeforeEach
    void setUpField() throws Exception {
        token = registerAdminToken();
        establishmentId = createEstablishment(token);
        fieldId = createField(token, establishmentId);
        operatorId = createOperator(token, null);
        machineId = createMachineWithWidth(token, "TRACTOR-001", "10");
        installDevice(token, machineId, createDevice(token, "AGM-0001"), NOW.minus(Duration.ofDays(1)));
        topic = topic(organizationIdOf(token), "AGM-0001");
    }

    protected String createOrder(String orderMachineId) throws Exception {
        return read(postOrder(token, establishmentId, fieldId, orderMachineId, operatorId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDIENTE")), "$.id");
    }

    protected ResultActions postOrder(
            String userToken, String establishment, String field, String machine, String operator) throws Exception {
        return mockMvc.perform(authorized(json(post("/api/work-orders"),
                orderJson("Maíz", establishment, field, machine, operator)), userToken));
    }

    protected static String orderJson(
            String crop, String establishment, String field, String machine, String operator) {
        return """
                {"task": "SIEMBRA", "crop": "%s", "establishmentId": "%s", "fieldId": "%s", "machineId": "%s",
                 "operatorId": "%s"}
                """.formatted(crop, establishment, field, machine, operator);
    }

    protected ResultActions act(String userToken, String orderId, String action) throws Exception {
        return mockMvc.perform(authorized(post("/api/work-orders/{id}/{action}", orderId, action), userToken));
    }

    protected ResultActions orders(String userToken, String statuses) throws Exception {
        return mockMvc.perform(authorized(get("/api/work-orders").param("status", statuses), userToken))
                .andExpect(status().isOk());
    }

    protected String createEstablishment(String userToken) throws Exception {
        String clientId = read(mockMvc.perform(authorized(json(post("/api/clients"), """
                {"name": "Agropecuaria Test"}
                """), userToken)).andExpect(status().isCreated()), "$.id");
        return read(mockMvc.perform(authorized(json(post("/api/establishments"), """
                {"clientId": "%s", "name": "Campo Norte"}
                """.formatted(clientId)), userToken)).andExpect(status().isCreated()), "$.id");
    }

    protected String createField(String userToken, String establishment) throws Exception {
        double east = longitude(1_000);
        double north = latitude(500);
        return read(mockMvc.perform(authorized(json(post("/api/fields"), String.format(Locale.ROOT, """
                {"establishmentId": "%s", "name": "Lote 1", "boundary": {"type": "Polygon", "coordinates": [[
                 [%.7f, %.7f], [%.7f, %.7f], [%.7f, %.7f], [%.7f, %.7f], [%.7f, %.7f]]]}}
                """, establishment, WEST, SOUTH, east, SOUTH, east, north, WEST, north, WEST, SOUTH)), userToken))
                .andExpect(status().isCreated()), "$.id");
    }

    protected String createOperator(String userToken, String userId) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/operators"), """
                {"fullName": "Juan Pérez", "userId": %s}
                """.formatted(userId == null ? null : "\"" + userId + "\"")), userToken))
                .andExpect(status().isCreated()), "$.id");
    }

    protected String createMachineWithWidth(String userToken, String code, String width) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/machines"), machineJson(code, width)), userToken))
                .andExpect(status().isCreated()), "$.id");
    }

    protected void updateWidth(String width) throws Exception {
        mockMvc.perform(authorized(json(put("/api/machines/{id}", machineId), machineJson("TRACTOR-001", width)), token))
                .andExpect(status().isOk());
    }

    protected static String machineJson(String code, String width) {
        return """
                {"code": "%s", "type": "TRACTOR", "brand": "John Deere", "model": "6155M", "engineHours": 100,
                 "workingWidthM": %s, "active": true}
                """.formatted(code, width);
    }

    protected static double longitude(double eastM) {
        return WEST + eastM / METERS_PER_DEGREE_LONGITUDE;
    }

    protected static double latitude(double northM) {
        return SOUTH + northM / METERS_PER_DEGREE_LATITUDE;
    }
}
