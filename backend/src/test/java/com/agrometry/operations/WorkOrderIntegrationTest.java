package com.agrometry.operations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.operations.service.WorkProgressMonitor;
import com.agrometry.telemetry.TelemetryIntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** El lote mide 1000 m de este a oeste y 500 m de norte a sur, o sea 50 ha. La máquina trabaja a 10 m de ancho. */
class WorkOrderIntegrationTest extends TelemetryIntegrationTest {

    private static final double WEST = -64.0;
    private static final double SOUTH = -32.0;
    private static final double METERS_PER_DEGREE_LONGITUDE = 94_492;
    private static final double METERS_PER_DEGREE_LATITUDE = 110_879;
    private static final double TOLERANCE_HA = 0.01;

    private static final Instant SESSION_START = NOW.minus(Duration.ofHours(3));
    private static final Instant WORK_START = NOW.minus(Duration.ofHours(2));

    @Autowired
    private WorkProgressMonitor progressMonitor;

    private String token;
    private String establishmentId;
    private String fieldId;
    private String operatorId;
    private String machineId;
    private String topic;
    private long sequenceNumber;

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

    @Test
    @DisplayName("Una orden se inicia, pausa, reanuda y termina; un cambio de estado inválido devuelve 409")
    void orderGoesThroughItsStates() throws Exception {
        // Arrange
        String orderId = createOrder(machineId);

        // Act y Assert: pendiente, se puede editar pero no pausar ni terminar.
        act(token, orderId, "pause").andExpect(status().isConflict());
        act(token, orderId, "finish").andExpect(status().isConflict());
        updateOrder(token, orderId).andExpect(status().isOk()).andExpect(jsonPath("$.crop").value("Soja"));

        // Act y Assert: en curso, ya no se edita.
        act(token, orderId, "start").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EN_CURSO"))
                .andExpect(jsonPath("$.targetHectares").value(closeTo(50, 0.1)));
        act(token, orderId, "start").andExpect(status().isConflict());
        updateOrder(token, orderId).andExpect(status().isConflict());

        // Act y Assert
        act(token, orderId, "pause").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAUSADA"));
        act(token, orderId, "start").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EN_CURSO"));
        act(token, orderId, "finish").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TERMINADA"))
                .andExpect(jsonPath("$.finishedAt").isNotEmpty());

        // Act y Assert: una orden cerrada no se reabre, y sus dos sesiones quedaron cerradas.
        act(token, orderId, "start").andExpect(status().isConflict());
        act(token, orderId, "cancel").andExpect(status().isConflict());
        orders(token, "TERMINADA").andExpect(jsonPath("$.content", hasSize(1)));
        orders(token, "PENDIENTE,EN_CURSO,PAUSADA").andExpect(jsonPath("$.content", hasSize(0)));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM work_sessions WHERE work_order_id = ?::uuid AND ended_at IS NOT NULL",
                Long.class, orderId)).isEqualTo(2);
    }

    @Test
    @DisplayName("Un recorrido conocido da las hectáreas esperadas, y repetir una pasada no las aumenta")
    void overlappingPassesCountOnce() throws Exception {
        // Arrange
        String orderId = startOrder(machineId);

        // Act y Assert: 600 m por 10 m de ancho son 0,6 ha.
        pass(WORK_START, 200, 100, 7);
        progressMonitor.updateProgress();
        expectHectares(orderId, 0.6);

        // Act y Assert: la misma pasada otra vez.
        pass(WORK_START.plusSeconds(600), 200, 100, 7);
        progressMonitor.updateProgress();
        expectHectares(orderId, 0.6);

        // Act y Assert: una pasada corrida 5 m solo suma la mitad que no estaba cubierta.
        pass(WORK_START.plusSeconds(1_200), 200, 105, 7);
        progressMonitor.updateProgress();
        expectHectares(orderId, 0.9);
        orders(token, "EN_CURSO").andExpect(jsonPath("$.content[0].progressPct").value(closeTo(1.8, 0.1)));
    }

    @Test
    @DisplayName("No suma lo recorrido fuera del lote, fuera de la sesión, en transporte ni durante un corte de señal")
    void onlyWorkInsideFieldAndSessionCounts() throws Exception {
        // Arrange
        String orderId = startOrder(machineId);

        // Act: empieza 300 m antes del límite oeste; adentro quedan 300 m, que son 0,3 ha.
        pass(WORK_START, -300, 100, 7);
        // Antes de iniciar la orden.
        pass(SESSION_START.minusSeconds(1_800), 200, 200, 7);
        // En transporte.
        for (int point = 0; point < 7; point++) {
            send(WORK_START.plusSeconds(1_200 + point * 30L), 200 + point * 100, 300, false);
        }
        // Dos puntos separados por más de un minuto: no se sabe qué hizo en el medio.
        send(WORK_START.plusSeconds(2_400), 200, 400, true);
        send(WORK_START.plusSeconds(2_461), 800, 400, true);
        progressMonitor.updateProgress();

        // Assert
        expectHectares(orderId, 0.3);
    }

    @Test
    @DisplayName("Un dato atrasado suma a su sesión aunque la orden esté terminada, y un duplicado no cambia nada")
    void lateTelemetryIsAddedToFinishedOrder() throws Exception {
        // Arrange: faltan los puntos intermedios de la pasada, que quedaron sin señal.
        String orderId = startOrder(machineId);
        send(WORK_START, 200, 100, true);
        send(WORK_START.plusSeconds(180), 800, 100, true);
        act(token, orderId, "finish").andExpect(status().isOk());
        progressMonitor.updateProgress();
        expectHectares(orderId, 0);

        // Act
        long firstLate = sequenceNumber + 1;
        for (int point = 1; point < 6; point++) {
            send(WORK_START.plusSeconds(point * 30L), 200 + point * 100, 100, true);
        }
        progressMonitor.updateProgress();

        // Assert
        expectHectares(orderId, 0.6);

        // Act
        sequenceNumber = firstLate - 1;
        send(WORK_START.plusSeconds(30), 300, 100, true);
        progressMonitor.updateProgress();

        // Assert
        expectHectares(orderId, 0.6);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM telemetry_events WHERE machine_id = ?::uuid", Long.class, machineId)).isEqualTo(7);
    }

    @Test
    @DisplayName("Sin ancho de labor no se informan hectáreas ni avance; al cargarlo y reanudar, vale para lo ya hecho")
    void missingWidthHidesHectares() throws Exception {
        // Arrange
        updateWidth("null");
        String orderId = startOrder(machineId);
        pass(WORK_START, 200, 100, 7);

        // Act
        progressMonitor.updateProgress();

        // Assert
        orders(token, "EN_CURSO")
                .andExpect(jsonPath("$.content[0].progressUpdatedAt").isNotEmpty())
                .andExpect(jsonPath("$.content[0].estimatedHectares").value(nullValue()))
                .andExpect(jsonPath("$.content[0].progressPct").value(nullValue()));

        // Act
        act(token, orderId, "pause").andExpect(status().isOk());
        updateWidth("10");
        act(token, orderId, "start").andExpect(status().isOk());
        progressMonitor.updateProgress();

        // Assert
        expectHectares(orderId, 0.6);

        // Act: editar la máquina después no cambia lo ya trabajado.
        updateWidth("20");
        act(token, orderId, "finish").andExpect(status().isOk());
        progressMonitor.updateProgress();

        // Assert
        expectHectares(orderId, 0.6);
    }

    @Test
    @DisplayName("Una máquina no puede trabajar en dos órdenes, ni aunque se inicien al mismo tiempo")
    void machineWorksOnOneOrderAtATime() throws Exception {
        // Arrange
        String first = createOrder(machineId);
        String second = createOrder(machineId);
        CyclicBarrier together = new CyclicBarrier(2);

        // Act
        List<Integer> statuses;
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Callable<Integer>> starts = List.of(first, second).stream()
                    .<Callable<Integer>>map(orderId -> () -> {
                        together.await();
                        return act(token, orderId, "start").andReturn().getResponse().getStatus();
                    })
                    .toList();
            List<Future<Integer>> results = executor.invokeAll(starts);
            statuses = List.of(results.get(0).get(), results.get(1).get());
        }

        // Assert
        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        orders(token, "EN_CURSO").andExpect(jsonPath("$.content", hasSize(1)));

        // Act y Assert: al pausar la que quedó en curso, la otra se puede iniciar.
        String started = statuses.get(0) == 200 ? first : second;
        String waiting = statuses.get(0) == 200 ? second : first;
        act(token, waiting, "start").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La máquina ya está trabajando en otra orden"));
        act(token, started, "pause").andExpect(status().isOk());
        act(token, waiting, "start").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Lo de otra organización devuelve 404, y un operador solo puede operar sus propias órdenes")
    void accessDependsOnOrganizationAndRole() throws Exception {
        // Arrange
        String foreignOrder = createOrder(machineId);
        String strangerToken = registerAdminToken();
        String strangerEstablishment = createEstablishment(strangerToken);
        String strangerField = createField(strangerToken, strangerEstablishment);
        String strangerOperator = createOperator(strangerToken, null);
        String strangerMachine = createMachineWithWidth(strangerToken, "TRACTOR-001", "10");

        // Act y Assert: otra organización, tanto la orden como cada recurso que se le asigna.
        orders(strangerToken, "PENDIENTE").andExpect(jsonPath("$.content", hasSize(0)));
        updateOrder(strangerToken, foreignOrder).andExpect(status().isNotFound());
        for (String action : List.of("start", "pause", "finish", "cancel")) {
            act(strangerToken, foreignOrder, action).andExpect(status().isNotFound());
        }
        postOrder(strangerToken, establishmentId, strangerField, strangerMachine, strangerOperator)
                .andExpect(status().isNotFound());
        postOrder(strangerToken, strangerEstablishment, fieldId, strangerMachine, strangerOperator)
                .andExpect(status().isNotFound());
        postOrder(strangerToken, strangerEstablishment, strangerField, machineId, strangerOperator)
                .andExpect(status().isNotFound());
        postOrder(strangerToken, strangerEstablishment, strangerField, strangerMachine, operatorId)
                .andExpect(status().isNotFound());

        // Arrange
        String email = uniqueEmail();
        String userId = read(createUser(token, email, "OPERATOR").andExpect(status().isCreated()), "$.id");
        String operatorToken = read(login(email, PASSWORD), "$.accessToken");
        String technicianEmail = uniqueEmail();
        createUser(token, technicianEmail, "TECHNICIAN").andExpect(status().isCreated());
        String technicianToken = read(login(technicianEmail, PASSWORD), "$.accessToken");
        String ownOrder = read(postOrder(
                token, establishmentId, fieldId, machineId, createOperator(token, userId)), "$.id");

        // Act y Assert: el operador opera la suya, pero no crea, edita, cancela ni opera la de otro.
        orders(operatorToken, "PENDIENTE").andExpect(jsonPath("$.content", hasSize(2)));
        postOrder(operatorToken, establishmentId, fieldId, machineId, operatorId).andExpect(status().isForbidden());
        updateOrder(operatorToken, ownOrder).andExpect(status().isForbidden());
        act(operatorToken, ownOrder, "cancel").andExpect(status().isForbidden());
        act(operatorToken, foreignOrder, "start").andExpect(status().isForbidden());
        act(operatorToken, ownOrder, "start").andExpect(status().isOk());
        act(operatorToken, ownOrder, "pause").andExpect(status().isOk());
        act(operatorToken, ownOrder, "finish").andExpect(status().isOk());

        // Act y Assert: el técnico solo consulta.
        orders(technicianToken, "PENDIENTE").andExpect(jsonPath("$.content", hasSize(1)));
        act(technicianToken, foreignOrder, "start").andExpect(status().isForbidden());
    }

    /** Hacia el este, a 100 m cada 30 segundos. */
    private void pass(Instant from, double eastM, double northM, int points) {
        for (int point = 0; point < points; point++) {
            send(from.plusSeconds(point * 30L), eastM + point * 100, northM, true);
        }
    }

    private void send(Instant measuredAt, double eastM, double northM, boolean working) {
        handle(topic, String.format(Locale.ROOT, """
                {"sequenceNumber": %d, "measuredAt": "%s", "longitude": %.7f, "latitude": %.7f,
                 "speedKmh": 12, "engineRpm": 1900, "implementActive": %s}
                """, ++sequenceNumber, measuredAt, longitude(eastM), latitude(northM), working));
    }

    private void expectHectares(String orderId, double expected) throws Exception {
        orders(token, "EN_CURSO,PAUSADA,TERMINADA")
                .andExpect(jsonPath("$.content[0].id").value(orderId))
                .andExpect(jsonPath("$.content[0].estimatedHectares").value(closeTo(expected, TOLERANCE_HA)));
    }

    /** Adelanta el inicio de la sesión para poder enviar telemetría pasada. */
    private String startOrder(String orderMachineId) throws Exception {
        String orderId = createOrder(orderMachineId);
        act(token, orderId, "start").andExpect(status().isOk());
        jdbcTemplate.update("UPDATE work_sessions SET started_at = ?::timestamptz WHERE work_order_id = ?::uuid",
                SESSION_START.toString(), orderId);
        return orderId;
    }

    private String createOrder(String orderMachineId) throws Exception {
        return read(postOrder(token, establishmentId, fieldId, orderMachineId, operatorId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDIENTE")), "$.id");
    }

    private ResultActions postOrder(
            String userToken, String establishment, String field, String machine, String operator) throws Exception {
        return mockMvc.perform(authorized(json(post("/api/work-orders"),
                orderJson("Maíz", establishment, field, machine, operator)), userToken));
    }

    private ResultActions updateOrder(String userToken, String orderId) throws Exception {
        return mockMvc.perform(authorized(json(put("/api/work-orders/{id}", orderId),
                orderJson("Soja", establishmentId, fieldId, machineId, operatorId)), userToken));
    }

    private static String orderJson(
            String crop, String establishment, String field, String machine, String operator) {
        return """
                {"task": "SIEMBRA", "crop": "%s", "establishmentId": "%s", "fieldId": "%s", "machineId": "%s",
                 "operatorId": "%s"}
                """.formatted(crop, establishment, field, machine, operator);
    }

    private ResultActions act(String userToken, String orderId, String action) throws Exception {
        return mockMvc.perform(authorized(post("/api/work-orders/{id}/{action}", orderId, action), userToken));
    }

    private ResultActions orders(String userToken, String statuses) throws Exception {
        return mockMvc.perform(authorized(get("/api/work-orders").param("status", statuses), userToken))
                .andExpect(status().isOk());
    }

    private String createEstablishment(String userToken) throws Exception {
        String clientId = read(mockMvc.perform(authorized(json(post("/api/clients"), """
                {"name": "Agropecuaria Test"}
                """), userToken)).andExpect(status().isCreated()), "$.id");
        return read(mockMvc.perform(authorized(json(post("/api/establishments"), """
                {"clientId": "%s", "name": "Campo Norte"}
                """.formatted(clientId)), userToken)).andExpect(status().isCreated()), "$.id");
    }

    private String createField(String userToken, String establishment) throws Exception {
        double east = longitude(1_000);
        double north = latitude(500);
        return read(mockMvc.perform(authorized(json(post("/api/fields"), String.format(Locale.ROOT, """
                {"establishmentId": "%s", "name": "Lote 1", "boundary": {"type": "Polygon", "coordinates": [[
                 [%.7f, %.7f], [%.7f, %.7f], [%.7f, %.7f], [%.7f, %.7f], [%.7f, %.7f]]]}}
                """, establishment, WEST, SOUTH, east, SOUTH, east, north, WEST, north, WEST, SOUTH)), userToken))
                .andExpect(status().isCreated()), "$.id");
    }

    private String createOperator(String userToken, String userId) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/operators"), """
                {"fullName": "Juan Pérez", "userId": %s}
                """.formatted(userId == null ? null : "\"" + userId + "\"")), userToken))
                .andExpect(status().isCreated()), "$.id");
    }

    private String createMachineWithWidth(String userToken, String code, String width) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/machines"), machineJson(code, width)), userToken))
                .andExpect(status().isCreated()), "$.id");
    }

    private void updateWidth(String width) throws Exception {
        mockMvc.perform(authorized(json(put("/api/machines/{id}", machineId), machineJson("TRACTOR-001", width)), token))
                .andExpect(status().isOk());
    }

    private static String machineJson(String code, String width) {
        return """
                {"code": "%s", "type": "TRACTOR", "brand": "John Deere", "model": "6155M", "engineHours": 100,
                 "workingWidthM": %s, "active": true}
                """.formatted(code, width);
    }

    private static double longitude(double eastM) {
        return WEST + eastM / METERS_PER_DEGREE_LONGITUDE;
    }

    private static double latitude(double northM) {
        return SOUTH + northM / METERS_PER_DEGREE_LATITUDE;
    }
}
