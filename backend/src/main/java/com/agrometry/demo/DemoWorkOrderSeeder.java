package com.agrometry.demo;

import com.agrometry.fleet.entity.Field;
import com.agrometry.fleet.entity.Machine;
import com.agrometry.maintenance.config.MaintenanceProperties;
import com.agrometry.operations.config.OperationsProperties;
import com.agrometry.operations.entity.WorkOrder;
import com.agrometry.operations.entity.WorkSession;
import com.agrometry.operations.model.WorkOrderStatus;
import com.agrometry.operations.model.WorkTask;
import com.agrometry.operations.repository.WorkProgressRepository;
import com.agrometry.telemetry.model.OperationalStatus;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Órdenes en curso, pendientes y terminadas, con el recorrido de los días anteriores. El avance no se inventa: lo
 * calcula la misma consulta que usa la aplicación.
 */
@Component
@Profile("demo")
class DemoWorkOrderSeeder {

    private static final Duration SAMPLE_INTERVAL = Duration.ofSeconds(30);
    private static final LocalTime WORKDAY_START = LocalTime.of(8, 0);
    private static final int SAMPLES_PER_DAY = (int) Duration.ofHours(9).dividedBy(SAMPLE_INTERVAL);
    private static final int BATCH_SIZE = 500;

    private final EntityManager entityManager;
    private final JdbcTemplate jdbcTemplate;
    private final WorkProgressRepository progressRepository;
    private final OperationsProperties operationsProperties;
    private final ZoneId zone;

    DemoWorkOrderSeeder(
            EntityManager entityManager,
            JdbcTemplate jdbcTemplate,
            WorkProgressRepository progressRepository,
            OperationsProperties operationsProperties,
            MaintenanceProperties maintenanceProperties) {
        this.entityManager = entityManager;
        this.jdbcTemplate = jdbcTemplate;
        this.progressRepository = progressRepository;
        this.operationsProperties = operationsProperties;
        this.zone = maintenanceProperties.zone();
    }

    private record Equipment(Machine machine, UUID operatorId, UUID deviceId) {
    }

    void seed(UUID organizationId) {
        Long existing = entityManager.createQuery(
                        "select count(o) from WorkOrder o where o.organizationId = :organizationId", Long.class)
                .setParameter("organizationId", organizationId)
                .getSingleResult();
        if (existing > 0) {
            return;
        }

        // Las que están en curso usan el lote que el simulador le da a cada máquina, para que avancen en vivo.
        equipment(organizationId, "COSECHADORA-001").ifPresent(harvester -> {
            LocalDate start = worked(harvester, WorkTask.COSECHA, "Maíz", "Lote 1", 0.65, 6,
                    dayBeforeTelemetry(harvester), WorkOrderStatus.EN_CURSO);
            worked(harvester, WorkTask.COSECHA, "Trigo", "Lote A", 1, 6, start.minusDays(3), WorkOrderStatus.TERMINADA);
        });
        equipment(organizationId, "PULVERIZADORA-001").ifPresent(sprayer -> {
            LocalDate start = worked(sprayer, WorkTask.PULVERIZACION, "Soja", "Lote 2", 0.4, 18,
                    dayBeforeTelemetry(sprayer), WorkOrderStatus.EN_CURSO);
            worked(sprayer, WorkTask.PULVERIZACION, "Soja", "Lote B", 1, 18, start.minusDays(3),
                    WorkOrderStatus.TERMINADA);
        });
        equipment(organizationId, "TRACTOR-001").ifPresent(tractor -> {
            worked(tractor, WorkTask.SIEMBRA, "Soja de segunda", "Lote A", 0.3, 8,
                    dayBeforeTelemetry(tractor), WorkOrderStatus.PAUSADA);

            LocalDate today = LocalDate.now(zone);
            pending(tractor, WorkTask.TRANSPORTE, "Grano", "Lote 1", today.plusDays(1), null);
            pending(tractor, WorkTask.FERTILIZACION, "Soja", "Lote B", today.plusDays(3), null);
            pending(tractor, WorkTask.LABRANZA, null, "Lote 1", null, "Al terminar la cosecha");
        });
    }

    private void pending(
            Equipment equipment, WorkTask task, String crop, String fieldName, LocalDate plannedDate, String notes) {
        field(equipment, fieldName)
                .ifPresent(field -> entityManager.persist(order(equipment, task, crop, field, plannedDate, notes)));
    }

    /** Devuelve el primer día de trabajo. */
    private LocalDate worked(
            Equipment equipment, WorkTask task, String crop, String fieldName, double share, double speedKmh,
            LocalDate lastDay, WorkOrderStatus status) {
        Optional<Field> field = field(equipment, fieldName);
        if (field.isEmpty() || equipment.machine().getWorkingWidthM() == null) {
            return lastDay;
        }
        List<DemoTrack.Point> track = DemoTrack.through(
                field.get().getBoundary(), equipment.machine().getWorkingWidthM().doubleValue(), share,
                speedKmh / 3.6 * SAMPLE_INTERVAL.toSeconds());
        int days = Math.ceilDiv(track.size(), SAMPLES_PER_DAY);
        LocalDate firstDay = lastDay.minusDays(days - 1L);

        WorkOrder order = order(equipment, task, crop, field.get(), firstDay, null);
        order.changeStatus(WorkOrderStatus.EN_CURSO, startOf(firstDay));
        entityManager.persist(order);

        Instant end = startOf(firstDay);
        for (int day = 0; day < days; day++) {
            Instant start = startOf(firstDay.plusDays(day));
            List<DemoTrack.Point> samples =
                    track.subList(day * SAMPLES_PER_DAY, Math.min((day + 1) * SAMPLES_PER_DAY, track.size()));
            insertTelemetry(equipment, samples, start, speedKmh);
            end = start.plus(SAMPLE_INTERVAL.multipliedBy(samples.size()));
            addSession(order, equipment, start, end);
        }
        if (status == WorkOrderStatus.EN_CURSO) {
            addSession(order, equipment, Instant.now(), null);
        } else {
            order.changeStatus(status, end);
        }

        entityManager.flush();
        progressRepository.updateProgress(order.getId(), operationsProperties.maxTrackGap(), Instant.now());
        return firstDay;
    }

    private WorkOrder order(
            Equipment equipment, WorkTask task, String crop, Field field, LocalDate plannedDate, String notes) {
        WorkOrder order = new WorkOrder(equipment.machine().getOrganizationId());
        order.update(task, crop, field.getEstablishment().getId(), task == WorkTask.TRANSPORTE ? null : field.getId(),
                equipment.machine().getId(), equipment.operatorId(), plannedDate, notes);
        return order;
    }

    /** Se guarda ya cerrada: la base no admite, ni por un momento, dos sesiones abiertas de una máquina. */
    private void addSession(WorkOrder order, Equipment equipment, Instant start, Instant end) {
        WorkSession session = new WorkSession(order, equipment.machine().getWorkingWidthM(), start);
        session.end(end);
        entityManager.persist(session);
    }

    /** Solo va al historial: no toca el estado actual de la máquina ni genera alertas. */
    private void insertTelemetry(
            Equipment equipment, List<DemoTrack.Point> samples, Instant start, double speedKmh) {
        List<Object[]> rows = IntStream.range(0, samples.size())
                .mapToObj(index -> {
                    DemoTrack.Point point = samples.get(index);
                    OffsetDateTime measuredAt =
                            start.plus(SAMPLE_INTERVAL.multipliedBy(index)).atOffset(ZoneOffset.UTC);
                    OperationalStatus status =
                            point.working() ? OperationalStatus.TRABAJANDO : OperationalStatus.EN_TRANSPORTE;
                    return new Object[] {
                        equipment.machine().getOrganizationId(), equipment.machine().getId(), equipment.deviceId(),
                        index, measuredAt, measuredAt, point.longitude(), point.latitude(), speedKmh, point.working(),
                        status.name()
                    };
                })
                .toList();
        jdbcTemplate.batchUpdate("""
                INSERT INTO telemetry_events (
                    organization_id, machine_id, device_id, sequence_number, measured_at, received_at, location,
                    speed_kmh, implement_active, operational_status)
                VALUES (?, ?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326), ?, ?, ?)
                ON CONFLICT ON CONSTRAINT uk_telemetry_events_natural_key DO NOTHING
                """, rows, BATCH_SIZE, (statement, row) -> {
            for (int column = 0; column < row.length; column++) {
                statement.setObject(column + 1, row[column]);
            }
        });
    }

    /** En una demo ya usada, el recorrido ficticio tiene que ser anterior a los datos del simulador. */
    private LocalDate dayBeforeTelemetry(Equipment equipment) {
        OffsetDateTime first = jdbcTemplate.queryForObject(
                "SELECT min(measured_at) FROM telemetry_events WHERE machine_id = ?",
                OffsetDateTime.class, equipment.machine().getId());
        Instant reference = first == null ? Instant.now() : first.toInstant();
        return LocalDate.ofInstant(reference, zone).minusDays(1);
    }

    private Instant startOf(LocalDate day) {
        return day.atTime(WORKDAY_START).atZone(zone).toInstant();
    }

    private Optional<Equipment> equipment(UUID organizationId, String code) {
        return entityManager.createQuery("""
                        select m, a.operator.id, i.device.id
                        from Machine m
                        join OperatorAssignment a on a.machine = m and a.endedAt is null
                        join DeviceInstallation i on i.machine = m and i.removedAt is null
                        where m.organizationId = :organizationId and m.code = :code and m.active
                        """, Object[].class)
                .setParameter("organizationId", organizationId)
                .setParameter("code", code)
                .getResultStream()
                .findFirst()
                .map(row -> new Equipment((Machine) row[0], (UUID) row[1], (UUID) row[2]));
    }

    private Optional<Field> field(Equipment equipment, String name) {
        return entityManager.createQuery("""
                        select f from Field f join fetch f.establishment
                        where f.organizationId = :organizationId and f.name = :name and f.active
                        """, Field.class)
                .setParameter("organizationId", equipment.machine().getOrganizationId())
                .setParameter("name", name)
                .getResultStream()
                .findFirst();
    }
}
