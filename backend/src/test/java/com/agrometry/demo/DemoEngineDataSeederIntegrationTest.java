package com.agrometry.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.analytics.service.DailyUsageMonitor;
import com.agrometry.operations.FieldWorkIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

/**
 * La demo se carga una sola vez, al arrancar la aplicación con su perfil. Cada test deshace sus cambios al terminar.
 * La organización que crea {@link FieldWorkIntegrationTest} hace de organización ajena.
 */
@ActiveProfiles("demo")
@TestPropertySource(properties = "agrometry.demo.admin-password=" + DemoEngineDataSeederIntegrationTest.DEMO_PASSWORD)
@Transactional
class DemoEngineDataSeederIntegrationTest extends FieldWorkIntegrationTest {

    static final String DEMO_PASSWORD = "Demo-solo-para-tests";

    private static final String DEMO_EMAIL = "demo@agrometry.local";
    private static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final double IDLE_HOURS_PER_WORKDAY = 0.75;

    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private DailyUsageMonitor usageMonitor;

    @Autowired
    private EntityManager entityManager;

    private UUID demoId;

    private record EngineRange(
            int powerHp, String status, double minRpm, double maxRpm, double minFuel, double maxFuel) {
    }

    private record Session(UUID machineId, String startedAt, String endedAt) {
    }

    @BeforeEach
    void findDemoOrganization() {
        demoId = jdbcTemplate.queryForObject(
                "SELECT organization_id FROM users WHERE email = ?", UUID.class, DEMO_EMAIL);
    }

    @Test
    @DisplayName("Una demo nueva tiene RPM y consumo acordes al estado y la potencia en todo el recorrido histórico")
    void newDemoHasEngineDataInRange() {
        // Arrange
        Map<String, Double> rpmByStatus = Map.of("TRABAJANDO", 1_950.0, "EN_TRANSPORTE", 1_700.0, "RALENTI", 850.0);
        Map<String, Double> loadByStatus = Map.of("TRABAJANDO", 0.75, "EN_TRANSPORTE", 0.45, "RALENTI", 0.10);

        // Act: la carga ya se hizo al arrancar.
        List<EngineRange> ranges = jdbcTemplate.query("""
                SELECT m.power_hp, e.operational_status, min(e.engine_rpm), max(e.engine_rpm),
                       min(e.fuel_rate_lph), max(e.fuel_rate_lph)
                FROM telemetry_events e JOIN machines m ON m.id = e.machine_id
                WHERE e.organization_id = ?
                GROUP BY m.power_hp, e.operational_status
                """, (rs, row) -> new EngineRange(
                rs.getInt(1), rs.getString(2), rs.getDouble(3), rs.getDouble(4), rs.getDouble(5), rs.getDouble(6)),
                demoId);

        // Assert: tres máquinas por tres estados, con una variación del 2 % en las RPM y del 5 % en el consumo.
        assertThat(eventsWithoutEngineData()).isZero();
        assertThat(ranges).hasSize(9).allSatisfy(range -> {
            double rpm = rpmByStatus.get(range.status());
            double fuel = range.powerHp() * loadByStatus.get(range.status()) * 0.19;
            assertThat(range.minRpm()).isGreaterThanOrEqualTo(rpm * 0.98 - 0.5);
            assertThat(range.maxRpm()).isLessThanOrEqualTo(rpm * 1.02 + 0.5);
            assertThat(range.minFuel()).isGreaterThanOrEqualTo(fuel * 0.95 - 0.051);
            assertThat(range.maxFuel()).isLessThanOrEqualTo(fuel * 1.05 + 0.051);
        });
    }

    @Test
    @DisplayName("Cada jornada suma ralentí 20 minutos antes y 25 después, fuera de las órdenes y sin cambiar el L/ha")
    void idleTimeSurroundsWorkdaysWithoutChangingLitersPerHectare() throws Exception {
        // Arrange
        List<Session> workdays = closedSessions();

        // Act
        String report = refreshedReport();

        // Assert
        assertThat(workdays).isNotEmpty().allSatisfy(workday -> {
            assertThat(idleEvents(workday, """
                    measured_at >= ?::timestamptz - interval '20 minutes' AND measured_at < ?::timestamptz
                    """, workday.startedAt())).isEqualTo(40);
            assertThat(idleEvents(workday, """
                    measured_at >= ?::timestamptz AND measured_at <= ?::timestamptz + interval '25 minutes'
                    """, workday.endedAt())).isEqualTo(51);
        });
        assertThat(number(report, "$.totals.idleHours"))
                .isCloseTo(workdays.size() * IDLE_HOURS_PER_WORKDAY, within(0.01));
        assertThat(jdbcTemplate.queryForObject("""
                SELECT sum(idle_seconds) FROM machine_daily_usage
                WHERE organization_id = ? AND work_order_id IS NOT NULL
                """, Double.class, demoId)).isZero();

        // Act: el mismo recorrido con una sola medición en ralentí, la que cierra el último tramo de cada jornada.
        jdbcTemplate.update("""
                DELETE FROM telemetry_events e
                WHERE e.organization_id = ? AND e.operational_status = 'RALENTI' AND NOT EXISTS (
                    SELECT 1 FROM work_sessions s WHERE s.machine_id = e.machine_id AND s.ended_at = e.measured_at)
                """, demoId);
        String withoutIdle = refreshedReport();

        // Assert
        List<Number> litersPerHectare = JsonPath.read(report, "$.machines[*].estimatedLitersPerHectare");
        assertThat(litersPerHectare).hasSize(3).doesNotContainNull();
        assertThat(JsonPath.<List<Number>>read(withoutIdle, "$.machines[*].estimatedLitersPerHectare"))
                .isEqualTo(litersPerHectare);
        assertThat(number(withoutIdle, "$.totals.fuelLiters")).isLessThan(number(report, "$.totals.fuelLiters"));
    }

    @Test
    @DisplayName("Ejecutarlo otra vez no agrega mediciones, no cambia valores ni obliga a recalcular el resumen")
    void runningAgainChangesNothing() {
        // Arrange
        usageMonitor.refresh();
        String eventsBefore = fingerprint(demoId);
        long lastEventIdBefore = lastSummarizedEventId();

        // Act
        runSeeder();

        // Assert
        assertThat(fingerprint(demoId)).isEqualTo(eventsBefore);
        assertThat(lastSummarizedEventId()).isEqualTo(lastEventIdBefore).isPositive();
    }

    @Test
    @DisplayName("Una demo anterior a los reportes, ya resumida sin consumo, se completa y el reporte muestra litros")
    void olderDemoIsCompleted() throws Exception {
        // Arrange
        removeEngineData();
        String before = refreshedReport();
        assertThat(JsonPath.<String>read(before, "$.totals.fuelCoverage")).isEqualTo("SIN_DATOS");
        assertThat(number(before, "$.totals.workingHours")).isPositive();

        // Act
        runSeeder();

        // Assert
        String after = report();
        assertThat(eventsWithoutEngineData()).isZero();
        assertThat(JsonPath.<String>read(after, "$.totals.fuelCoverage")).isEqualTo("COMPLETA");
        assertThat(number(after, "$.totals.fuelLiters")).isPositive();
        int workdays = closedSessions().size();
        assertThat(number(after, "$.totals.idleHours"))
                .isCloseTo(workdays * IDLE_HOURS_PER_WORKDAY, within(0.01));
        // El ralentí cierra el último tramo de 30 segundos de cada jornada, que antes no sumaba.
        assertThat(number(after, "$.totals.workingHours"))
                .isCloseTo(number(before, "$.totals.workingHours") + workdays * 30 / 3_600.0, within(0.011));
    }

    @Test
    @DisplayName("No modifica los datos del simulador, aunque les falten sensores, ni agrega ralentí a la sesión abierta")
    void simulatorDataIsNotTouched() {
        // Arrange: cada medición cumple todas las condiciones de una histórica menos una.
        removeEngineData();
        Session workday = closedSessions().getFirst();
        Session open = sessions("ended_at IS NULL").getFirst();
        List<Long> simulated = List.of(
                insertEvent(workday, 1, 1_800_000_000L, 0, null),
                insertEvent(workday, 2, 5, 1, null),
                insertEvent(workday, 3, 5, 0, 1_500.0),
                insertEvent(open, 1, 5, 0, null));
        List<String> before = simulated.stream().map(this::eventRow).toList();

        // Act
        runSeeder();

        // Assert
        assertThat(eventsWithoutEngineData()).isEqualTo(simulated.size());
        assertThat(simulated.stream().map(this::eventRow)).isEqualTo(before);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT count(*) FROM telemetry_events e JOIN work_sessions s ON s.machine_id = e.machine_id
                WHERE s.organization_id = ? AND s.ended_at IS NULL AND e.measured_at >= s.started_at
                """, Long.class, demoId)).isEqualTo(1);
    }

    @Test
    @DisplayName("No modifica las mediciones de otra organización, aunque tengan la misma forma que las de la demo")
    void otherOrganizationIsNotTouched() throws Exception {
        // Arrange
        removeEngineData();
        UUID otherId = UUID.fromString(organizationIdOf(token));
        int copied = copyFirstWorkdayTo(otherId);
        String before = fingerprint(otherId);

        // Act
        runSeeder();

        // Assert
        assertThat(copied).isPositive();
        assertThat(fingerprint(otherId)).isEqualTo(before);
        assertThat(eventsWithoutEngineData()).isZero();
    }

    @Test
    @DisplayName("No cambia la última ubicación ni el estado actual, y no genera alertas de telemetría")
    void currentStatusAndAlertsAreNotAffected() {
        // Arrange: la carga inicial no dejó un estado ni alertas, y después llegó un mensaje del simulador.
        assertThat(machineStatuses()).isEmpty();
        assertThat(telemetryAlerts()).isZero();
        removeEngineData();
        handle(topic(demoId.toString(), "AGM-0001"), """
                {"sequenceNumber": 1800000000, "measuredAt": "%s", "longitude": -64.19, "latitude": -33.08,
                 "speedKmh": 8, "engineRpm": 1900, "implementActive": true}
                """.formatted(Instant.now()));
        entityManager.flush();
        List<String> before = machineStatuses();

        // Act
        runSeeder();

        // Assert
        assertThat(before).hasSize(1).first().asString().contains("TRABAJANDO");
        assertThat(machineStatuses()).isEqualTo(before);
        assertThat(telemetryAlerts()).isZero();
    }

    private void runSeeder() {
        seeder.run(new DefaultApplicationArguments());
        entityManager.flush();
    }

    /** Deja la demo como antes de que existieran los reportes. */
    private void removeEngineData() {
        deleteIdleEvents();
        jdbcTemplate.update(
                "UPDATE telemetry_events SET engine_rpm = NULL, fuel_rate_lph = NULL WHERE organization_id = ?", demoId);
    }

    private void deleteIdleEvents() {
        jdbcTemplate.update(
                "DELETE FROM telemetry_events WHERE organization_id = ? AND operational_status = 'RALENTI'", demoId);
    }

    /** Vuelve a resumir todo, porque el resumen no se entera de lo que el test modificó o borró. */
    private String refreshedReport() throws Exception {
        jdbcTemplate.update("UPDATE usage_refresh SET last_event_id = 0");
        return report();
    }

    private String report() throws Exception {
        usageMonitor.refresh();
        LocalDate today = LocalDate.now(ZONE);
        String demoToken = read(login(DEMO_EMAIL, DEMO_PASSWORD).andExpect(status().isOk()), "$.accessToken");
        return mockMvc.perform(authorized(get("/api/analytics/usage")
                        .param("from", today.minusDays(30).toString())
                        .param("to", today.toString()), demoToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static double number(String json, String path) {
        return JsonPath.<Number>read(json, path).doubleValue();
    }

    private List<Session> closedSessions() {
        return sessions("ended_at IS NOT NULL");
    }

    private List<Session> sessions(String condition) {
        return jdbcTemplate.query("""
                SELECT machine_id, started_at::text, ended_at::text FROM work_sessions
                WHERE organization_id = ? AND %s ORDER BY started_at, id
                """.formatted(condition), (rs, row) -> new Session(
                rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3)), demoId);
    }

    private long idleEvents(Session session, String period, String limit) {
        return jdbcTemplate.queryForObject("""
                SELECT count(*) FROM telemetry_events
                WHERE machine_id = ? AND operational_status = 'RALENTI' AND %s
                """.formatted(period), Long.class, session.machineId(), limit, limit);
    }

    private long eventsWithoutEngineData() {
        return jdbcTemplate.queryForObject("""
                SELECT count(*) FROM telemetry_events
                WHERE organization_id = ? AND (engine_rpm IS NULL OR fuel_rate_lph IS NULL)
                """, Long.class, demoId);
    }

    private String fingerprint(UUID organizationId) {
        return jdbcTemplate.queryForObject("""
                SELECT count(*) || ':' || md5(string_agg(e::text, ',' ORDER BY id))
                FROM telemetry_events e WHERE organization_id = ?
                """, String.class, organizationId);
    }

    private String eventRow(long id) {
        return jdbcTemplate.queryForObject("SELECT e::text FROM telemetry_events e WHERE id = ?", String.class, id);
    }

    private long lastSummarizedEventId() {
        return jdbcTemplate.queryForObject("SELECT last_event_id FROM usage_refresh", Long.class);
    }

    private List<String> machineStatuses() {
        return jdbcTemplate.queryForList(
                "SELECT s::text FROM machine_status s WHERE organization_id = ?", String.class, demoId);
    }

    private long telemetryAlerts() {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM alerts WHERE organization_id = ? AND type <> 'MANTENIMIENTO'", Long.class, demoId);
    }

    private long insertEvent(
            Session session, int secondsAfterStart, long sequenceNumber, int delaySeconds, Double engineRpm) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO telemetry_events (
                    organization_id, machine_id, device_id, sequence_number, measured_at, received_at,
                    engine_rpm, operational_status)
                SELECT i.organization_id, i.machine_id, i.device_id, ?, moment, moment + make_interval(secs => ?),
                       ?, 'TRABAJANDO'
                FROM device_installations i
                CROSS JOIN LATERAL (SELECT ?::timestamptz + make_interval(secs => ?)) measured (moment)
                WHERE i.machine_id = ? AND i.removed_at IS NULL
                RETURNING id
                """, Long.class, sequenceNumber, delaySeconds, engineRpm, session.startedAt(), secondsAfterStart,
                session.machineId());
    }

    private int copyFirstWorkdayTo(UUID organizationId) throws Exception {
        Session workday = closedSessions().getFirst();
        UUID otherMachineId = UUID.fromString(machineId);
        UUID orderId = UUID.fromString(createOrder(machineId));
        entityManager.flush();
        jdbcTemplate.update("""
                INSERT INTO work_sessions (id, organization_id, work_order_id, machine_id, started_at, ended_at)
                VALUES (gen_random_uuid(), ?, ?, ?, ?::timestamptz, ?::timestamptz)
                """, organizationId, orderId, otherMachineId, workday.startedAt(), workday.endedAt());
        return jdbcTemplate.update("""
                INSERT INTO telemetry_events (
                    organization_id, machine_id, device_id, sequence_number, measured_at, received_at, location,
                    speed_kmh, implement_active, operational_status)
                SELECT i.organization_id, i.machine_id, i.device_id, e.sequence_number, e.measured_at, e.received_at,
                       e.location, e.speed_kmh, e.implement_active, e.operational_status
                FROM telemetry_events e CROSS JOIN device_installations i
                WHERE e.machine_id = ? AND e.measured_at >= ?::timestamptz AND e.measured_at < ?::timestamptz
                  AND i.machine_id = ? AND i.removed_at IS NULL
                """, workday.machineId(), workday.startedAt(), workday.endedAt(), otherMachineId);
    }
}
