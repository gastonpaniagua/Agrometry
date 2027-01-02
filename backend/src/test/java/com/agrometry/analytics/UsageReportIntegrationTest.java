package com.agrometry.analytics;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.analytics.service.DailyUsageMonitor;
import com.agrometry.operations.FieldWorkIntegrationTest;
import com.agrometry.operations.service.WorkProgressMonitor;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

/** Cada medición está a 30 segundos de la anterior: 12 tramos son 0,1 horas. */
class UsageReportIntegrationTest extends FieldWorkIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final LocalDate DAY = LocalDate.now(ZONE).minusDays(3);
    private static final LocalDate NEXT_DAY = DAY.plusDays(1);
    private static final Instant START = at(DAY, "10:00");
    private static final double TOLERANCE = 0.011;

    private static final String WORKING = "\"speedKmh\": 12, \"engineRpm\": 1900, \"implementActive\": true";
    private static final String TRANSPORT = "\"speedKmh\": 25, \"engineRpm\": 1700, \"implementActive\": false";
    private static final String IDLE = "\"speedKmh\": 0, \"engineRpm\": 850, \"implementActive\": false";
    private static final String STOPPED = "\"speedKmh\": 0, \"engineRpm\": 0, \"implementActive\": false";
    private static final String UNKNOWN = "\"engineTemperatureC\": 80";

    @Autowired
    private WorkProgressMonitor progressMonitor;

    @Autowired
    private DailyUsageMonitor usageMonitor;

    private long sequenceNumber;

    @BeforeEach
    void installDeviceBeforeThePeriod() {
        jdbcTemplate.update("UPDATE device_installations SET installed_at = ?::timestamptz WHERE machine_id = ?::uuid",
                START.minus(Duration.ofDays(1)).toString(), machineId);
    }

    @Test
    @DisplayName("Un recorrido conocido da las horas por estado y los litros esperados")
    void knownActivityGivesHoursAndFuel() throws Exception {
        // Arrange
        send(START, 24, WORKING, 20.0);
        send(START.plusSeconds(720), 12, TRANSPORT, 10.0);
        send(START.plusSeconds(1_080), 12, IDLE, 3.0);
        send(START.plusSeconds(1_440), 12, STOPPED, 0.0);

        // Act
        ResultActions report = usage(DAY, DAY);

        // Assert
        for (String usage : new String[] {"$.machines[0].usage", "$.totals"}) {
            report.andExpect(jsonPath(usage + ".workingHours").value(0.2))
                    .andExpect(jsonPath(usage + ".transportHours").value(0.1))
                    .andExpect(jsonPath(usage + ".idleHours").value(0.1))
                    .andExpect(jsonPath(usage + ".engineHours").value(0.4))
                    .andExpect(jsonPath(usage + ".fuelLiters").value(5.3))
                    .andExpect(jsonPath(usage + ".fuelCoverage").value("COMPLETA"));
        }

        // Act: una máquina dada de baja sigue en los períodos en los que trabajó, pero no en los demás.
        jdbcTemplate.update("UPDATE machines SET active = false WHERE id = ?::uuid", machineId);

        // Assert
        usage(DAY, DAY).andExpect(jsonPath("$.machines", hasSize(1)));
        usage(NEXT_DAY, NEXT_DAY).andExpect(jsonPath("$.machines", hasSize(0)));
    }

    @Test
    @DisplayName("Un corte de señal no suma horas ni litros, y una medición sin estado no cuenta como ralentí")
    void gapsAndUnknownStatusAreNotCounted() throws Exception {
        // Arrange: 0,1 h de trabajo y, después de 61 segundos sin señal, 0,1 h sin sensores para saber el estado.
        send(START, 13, WORKING, 20.0);
        send(START.plusSeconds(421), 12, UNKNOWN, null);
        send(START.plusSeconds(781), 1, STOPPED, 0.0);

        // Act
        ResultActions report = usage(DAY, DAY);

        // Assert
        report.andExpect(jsonPath("$.totals.workingHours").value(0.1))
                .andExpect(jsonPath("$.totals.idleHours").value(0.0))
                .andExpect(jsonPath("$.totals.engineHours").value(0.1))
                .andExpect(jsonPath("$.totals.fuelLiters").value(2.0));
    }

    @Test
    @DisplayName("Un dato atrasado suma al día local en que se midió, y un duplicado no cambia nada")
    void lateDataCountsOnTheDayItWasMeasured() throws Exception {
        // Arrange: trabajó 3 minutos de cada lado de la medianoche, pero solo llegaron los extremos.
        Instant beforeMidnight = at(DAY, "23:57");
        send(beforeMidnight, 1, WORKING, 20.0);
        send(beforeMidnight.plusSeconds(360), 1, STOPPED, 0.0);
        usage(DAY, NEXT_DAY).andExpect(jsonPath("$.totals.workingHours").value(0.0));

        // Act
        long firstLate = sequenceNumber;
        send(beforeMidnight.plusSeconds(30), 11, WORKING, 20.0);

        // Assert
        usage(DAY, DAY).andExpect(jsonPath("$.totals.workingHours").value(0.05))
                .andExpect(jsonPath("$.totals.fuelLiters").value(1.0));
        usage(NEXT_DAY, NEXT_DAY).andExpect(jsonPath("$.totals.workingHours").value(0.05));

        // Act
        sequenceNumber = firstLate;
        send(beforeMidnight.plusSeconds(30), 11, WORKING, 20.0);

        // Assert
        usage(DAY, NEXT_DAY).andExpect(jsonPath("$.totals.workingHours").value(0.1))
                .andExpect(jsonPath("$.totals.fuelLiters").value(2.0));
    }

    @Test
    @DisplayName("Las hectáreas de una orden de dos días se reparten, y suman el total aunque se superpongan")
    void hectaresAreSplitByDay() throws Exception {
        // Arrange: la segunda pasada pisa la mitad de la primera (0,9 ha entre las dos) y la tercera, de 0,6 ha,
        // cruza la medianoche.
        finishedOrder(START, at(NEXT_DAY, "18:00"));
        pass(START, 100, 20.0);
        pass(at(NEXT_DAY, "10:00"), 105, 20.0);
        pass(at(DAY, "23:58").plusSeconds(30), 300, 20.0);

        // Act
        progressMonitor.updateProgress();

        // Assert
        usage(DAY, NEXT_DAY).andExpect(hectares(1.5));
        usage(DAY, DAY).andExpect(hectares(0.75));
        usage(NEXT_DAY, NEXT_DAY).andExpect(hectares(0.75));
        orders(token, "TERMINADA").andExpect(jsonPath("$.content[0].estimatedHectares").value(closeTo(1.5, TOLERANCE)));
    }

    @Test
    @DisplayName("Trabajar sin una orden suma combustible, pero no modifica el consumo por hectárea")
    void litersPerHectareOnlyUsesOrders() throws Exception {
        // Arrange: 1,4 L para 0,6 ha dentro de la orden.
        finishedOrder(START, START.plusSeconds(600));
        pass(START, 100, 24.0);
        send(START.plusSeconds(210), 1, STOPPED, 0.0);
        progressMonitor.updateProgress();
        usage(DAY, DAY).andExpect(jsonPath("$.totals.fuelLiters").value(1.4)).andExpect(litersPerHectare(2.33));

        // Act: 0,1 h más, con la orden ya terminada.
        send(START.plusSeconds(1_200), 12, WORKING, 20.0);
        send(START.plusSeconds(1_560), 1, STOPPED, 0.0);
        progressMonitor.updateProgress();

        // Assert
        usage(DAY, DAY).andExpect(jsonPath("$.totals.fuelLiters").value(3.4))
                .andExpect(hectares(0.6))
                .andExpect(litersPerHectare(2.33));
    }

    @Test
    @DisplayName("Sin ancho de labor no hay hectáreas ni L/ha, y sin sensor de consumo los litros no son cero")
    void missingDataIsNotReportedAsZero() throws Exception {
        // Arrange
        updateWidth("null");
        finishedOrder(START, START.plusSeconds(600));
        pass(START, 100, 20.0);

        // Act
        progressMonitor.updateProgress();

        // Assert
        usage(DAY, DAY).andExpect(jsonPath("$.totals.fuelLiters").value(1.0))
                .andExpect(jsonPath("$.machines[0].estimatedHectares").value(nullValue()))
                .andExpect(jsonPath("$.machines[0].missingWorkingWidth").value(true))
                .andExpect(jsonPath("$.machines[0].estimatedLitersPerHectare").value(nullValue()));

        // Arrange
        updateWidth("10");
        Instant nextStart = at(NEXT_DAY, "10:00");
        finishedOrder(nextStart, nextStart.plusSeconds(600));
        pass(nextStart, 200, null);

        // Act
        progressMonitor.updateProgress();

        // Assert
        usage(NEXT_DAY, NEXT_DAY).andExpect(hectares(0.6))
                .andExpect(jsonPath("$.machines[0].missingWorkingWidth").value(false))
                .andExpect(jsonPath("$.machines[0].usage.workingHours").value(0.05))
                .andExpect(jsonPath("$.machines[0].usage.fuelLiters").value(nullValue()))
                .andExpect(jsonPath("$.machines[0].usage.fuelCoverage").value("SIN_DATOS"))
                .andExpect(jsonPath("$.machines[0].estimatedLitersPerHectare").value(nullValue()));

        // Act: con el sensor en una parte del trabajo, los litros son parciales y no alcanzan para el L/ha.
        pass(nextStart.plusSeconds(300), 200, 20.0);

        // Assert
        usage(NEXT_DAY, NEXT_DAY).andExpect(jsonPath("$.machines[0].usage.fuelLiters").value(1.0))
                .andExpect(jsonPath("$.machines[0].usage.fuelCoverage").value("PARCIAL"))
                .andExpect(jsonPath("$.machines[0].estimatedLitersPerHectare").value(nullValue()));
    }

    @Test
    @DisplayName("Otra organización no ve estas máquinas ni sus totales, y un período inválido devuelve 400")
    void reportIsLimitedToOrganizationAndPeriod() throws Exception {
        // Arrange
        finishedOrder(START, START.plusSeconds(600));
        pass(START, 100, 20.0);
        progressMonitor.updateProgress();
        String strangerToken = registerAdminToken();
        String strangerMachine = createMachineWithWidth(strangerToken, "TRACTOR-001", "10");

        // Act y Assert
        usage(strangerToken, DAY, DAY).andExpect(status().isOk())
                .andExpect(jsonPath("$.machines", hasSize(1)))
                .andExpect(jsonPath("$.machines[0].machineId").value(strangerMachine))
                .andExpect(jsonPath("$.machines[0].estimatedHectares").value(nullValue()))
                .andExpect(jsonPath("$.totals.engineHours").value(0.0))
                .andExpect(jsonPath("$.totals.fuelLiters").value(nullValue()));
        mockMvc.perform(get("/api/analytics/usage").param("from", DAY.toString()).param("to", DAY.toString()))
                .andExpect(status().isUnauthorized());

        // Act y Assert: 31 días son válidos y 32 no.
        usage(token, NEXT_DAY, DAY).andExpect(status().isBadRequest());
        usage(token, DAY.minusDays(30), DAY).andExpect(status().isOk());
        usage(token, DAY.minusDays(31), DAY).andExpect(status().isBadRequest());
    }

    private static Instant at(LocalDate day, String time) {
        return day.atTime(LocalTime.parse(time)).atZone(ZONE).toInstant();
    }

    private ResultActions usage(LocalDate from, LocalDate to) throws Exception {
        return usage(token, from, to).andExpect(status().isOk());
    }

    /** Actualiza antes el resumen, como hace la tarea programada. */
    private ResultActions usage(String userToken, LocalDate from, LocalDate to) throws Exception {
        usageMonitor.refresh();
        return mockMvc.perform(authorized(get("/api/analytics/usage")
                .param("from", from.toString())
                .param("to", to.toString()), userToken));
    }

    private static ResultMatcher hectares(double expected) {
        return jsonPath("$.machines[0].estimatedHectares").value(closeTo(expected, TOLERANCE));
    }

    private static ResultMatcher litersPerHectare(double expected) {
        return jsonPath("$.machines[0].estimatedLitersPerHectare").value(closeTo(expected, 0.05));
    }

    /** La sesión se corre al pasado para que incluya la telemetría del test. */
    private void finishedOrder(Instant start, Instant end) throws Exception {
        String orderId = createOrder(machineId);
        act(token, orderId, "start").andExpect(status().isOk());
        act(token, orderId, "finish").andExpect(status().isOk());
        jdbcTemplate.update("""
                UPDATE work_sessions SET started_at = ?::timestamptz, ended_at = ?::timestamptz
                WHERE work_order_id = ?::uuid
                """, start.toString(), end.toString(), orderId);
    }

    /** 600 m hacia el este en 3 minutos: con 10 m de ancho son 0,6 ha. */
    private void pass(Instant from, double northM, Double fuelRateLph) {
        for (int point = 0; point < 7; point++) {
            send(from.plusSeconds(point * 30L), 200 + point * 100, northM, WORKING, fuelRateLph);
        }
    }

    /** Mediciones sin moverse, para los casos en los que no importa la superficie. */
    private void send(Instant from, int count, String sensors, Double fuelRateLph) {
        for (int index = 0; index < count; index++) {
            send(from.plusSeconds(index * 30L), 500, 250, sensors, fuelRateLph);
        }
    }

    private void send(Instant measuredAt, double eastM, double northM, String sensors, Double fuelRateLph) {
        handle(topic, String.format(Locale.ROOT, """
                {"sequenceNumber": %d, "measuredAt": "%s", "longitude": %.7f, "latitude": %.7f, "fuelRateLph": %s, %s}
                """, ++sequenceNumber, measuredAt, longitude(eastM), latitude(northM), fuelRateLph, sensors));
    }
}
