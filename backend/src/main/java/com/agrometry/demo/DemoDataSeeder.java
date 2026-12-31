package com.agrometry.demo;

import com.agrometry.auth.entity.Organization;
import com.agrometry.auth.entity.Role;
import com.agrometry.auth.entity.User;
import com.agrometry.auth.repository.OrganizationRepository;
import com.agrometry.auth.repository.UserRepository;
import com.agrometry.common.spatial.GeoJsonPolygon;
import com.agrometry.common.spatial.PolygonMapper;
import com.agrometry.fleet.entity.Client;
import com.agrometry.fleet.entity.Device;
import com.agrometry.fleet.entity.DeviceInstallation;
import com.agrometry.fleet.entity.Establishment;
import com.agrometry.fleet.entity.Field;
import com.agrometry.fleet.entity.Machine;
import com.agrometry.fleet.entity.MachineType;
import com.agrometry.fleet.entity.Operator;
import com.agrometry.fleet.entity.OperatorAssignment;
import com.agrometry.maintenance.config.MaintenanceProperties;
import com.agrometry.maintenance.entity.MaintenancePlan;
import com.agrometry.maintenance.entity.MaintenanceRecord;
import com.agrometry.maintenance.model.Currency;
import com.agrometry.maintenance.repository.MaintenanceQueryRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Carga datos ficticios solo con el perfil "demo". Si ya existen, no hace nada. */
@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String ADMIN_EMAIL = "demo@agrometry.local";

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntityManager entityManager;
    private final MaintenanceQueryRepository maintenanceQueryRepository;
    private final MaintenanceProperties maintenanceProperties;
    private final String adminPassword;

    public DemoDataSeeder(
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EntityManager entityManager,
            MaintenanceQueryRepository maintenanceQueryRepository,
            MaintenanceProperties maintenanceProperties,
            @Value("${agrometry.demo.admin-password}") String adminPassword) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.entityManager = entityManager;
        this.maintenanceQueryRepository = maintenanceQueryRepository;
        this.maintenanceProperties = maintenanceProperties;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmail(ADMIN_EMAIL)) {
            log.info("Los datos de demo ya estaban cargados");
        } else {
            seedOrganization();
        }
        seedMaintenance(userRepository.findByEmail(ADMIN_EMAIL).orElseThrow());
    }

    private void seedOrganization() {
        if (adminPassword.isBlank()) {
            throw new IllegalStateException("Definí DEMO_ADMIN_PASSWORD para usar el perfil demo");
        }

        Organization organization = organizationRepository.save(new Organization("Contratista Demo"));
        userRepository.save(new User(
                organization, "Administración Demo", ADMIN_EMAIL, passwordEncoder.encode(adminPassword), Role.ADMIN));

        UUID organizationId = organization.getId();
        seedFields(organizationId);
        seedMachines(organizationId);
        log.info("Datos de demo cargados para {}", ADMIN_EMAIL);
    }

    private void seedFields(UUID organizationId) {
        Establishment north = establishment(organizationId, "Agropecuaria El Ceibo", "Campo Norte", "Río Cuarto, Córdoba");
        field(north, "Lote 1", "Maíz", List.of(
                position(-64.1940, -33.0830), position(-64.1825, -33.0842), position(-64.1816, -33.0755),
                position(-64.1931, -33.0743), position(-64.1940, -33.0830)));
        field(north, "Lote 2", "Soja", List.of(
                position(-64.1815, -33.0843), position(-64.1710, -33.0854), position(-64.1701, -33.0767),
                position(-64.1806, -33.0756), position(-64.1815, -33.0843)));

        Establishment east = establishment(organizationId, "Estancia La Norteña", "La Esperanza", "Marcos Juárez, Córdoba");
        field(east, "Lote A", "Trigo", List.of(
                position(-62.1510, -32.7420), position(-62.1400, -32.7420), position(-62.1400, -32.7345),
                position(-62.1455, -32.7330), position(-62.1510, -32.7345), position(-62.1510, -32.7420)));
        field(east, "Lote B", "Soja", List.of(
                position(-62.1390, -32.7420), position(-62.1295, -32.7420), position(-62.1295, -32.7340),
                position(-62.1390, -32.7340), position(-62.1390, -32.7420)));
    }

    private void seedMachines(UUID organizationId) {
        machine(organizationId, "TRACTOR-001", MachineType.TRACTOR, "John Deere", "6155M", 2022, 155, "2450.0", "9.50",
                "Juan Pérez", "AGM-0001");
        machine(organizationId, "COSECHADORA-001", MachineType.HARVESTER, "CLAAS", "Lexion 6700", 2021, 408, "1830.0",
                "10.70", "María Gómez", "AGM-0002");
        machine(organizationId, "PULVERIZADORA-001", MachineType.SPRAYER, "PLA", "MAP II 3250", 2020, 180, "3120.0",
                "32.00", "Luis Fernández", "AGM-0003");
    }

    /** Va aparte para completar las demos creadas antes de que existiera el mantenimiento. */
    private void seedMaintenance(User admin) {
        UUID organizationId = admin.getOrganization().getId();
        if (!maintenanceQueryRepository.findPlans(organizationId, null, true).isEmpty()) {
            return;
        }
        servicedPlan(admin, "TRACTOR-001", "Aceite y filtros de motor", 250, 365, 60, "263", "385000");
        servicedPlan(admin, "COSECHADORA-001", "Engrase general", 50, null, 12, "44", "48000");
        servicedPlan(admin, "PULVERIZADORA-001", "Filtros y picos", null, 180, 40, "35", "96000");
        machineId(organizationId, "PULVERIZADORA-001").ifPresent(machineId -> entityManager.persist(
                service(admin, machineId, null, "Cambio de bomba", 27, "22", "Bomba centrífuga", "1150", Currency.USD)));
    }

    private void servicedPlan(
            User admin, String machineCode, String name, Integer intervalHours, Integer intervalDays,
            int daysAgo, String hoursAgo, String cost) {
        UUID organizationId = admin.getOrganization().getId();
        machineId(organizationId, machineCode).ifPresent(machineId -> {
            MaintenancePlan plan = new MaintenancePlan(
                    organizationId, machineId, daysBeforeToday(daysAgo), hoursBefore(organizationId, machineId, hoursAgo));
            plan.update(name, intervalHours, intervalDays);
            entityManager.persist(plan);
            entityManager.persist(
                    service(admin, machineId, plan.getId(), name, daysAgo, hoursAgo, null, cost, Currency.ARS));
        });
    }

    private MaintenanceRecord service(
            User admin, UUID machineId, UUID planId, String description, int daysAgo, String hoursAgo,
            String parts, String cost, Currency currency) {
        UUID organizationId = admin.getOrganization().getId();
        return new MaintenanceRecord(
                organizationId, machineId, planId, description, daysBeforeToday(daysAgo),
                hoursBefore(organizationId, machineId, hoursAgo), parts, new BigDecimal(cost), currency, admin.getId());
    }

    private LocalDate daysBeforeToday(int days) {
        return maintenanceProperties.today().minusDays(days);
    }

    /** Relativas a las horas actuales, porque en una demo en uso el simulador ya las hizo avanzar. */
    private BigDecimal hoursBefore(UUID organizationId, UUID machineId, String hours) {
        return maintenanceQueryRepository.findCurrentHours(organizationId, machineId)
                .subtract(new BigDecimal(hours))
                .max(BigDecimal.ZERO);
    }

    private Optional<UUID> machineId(UUID organizationId, String code) {
        return entityManager.createQuery(
                        "select m.id from Machine m where m.organizationId = :organizationId and m.code = :code", UUID.class)
                .setParameter("organizationId", organizationId)
                .setParameter("code", code)
                .getResultStream()
                .findFirst();
    }

    private Establishment establishment(UUID organizationId, String clientName, String name, String locality) {
        Client client = new Client(organizationId);
        client.update(clientName, null, null, null, null, null);
        entityManager.persist(client);

        Establishment establishment = new Establishment(organizationId);
        establishment.update(client, name, locality, null);
        entityManager.persist(establishment);
        return establishment;
    }

    private void field(Establishment establishment, String name, String crop, List<List<Double>> ring) {
        Field field = new Field(establishment.getOrganizationId(), establishment);
        field.update(name, crop, null, PolygonMapper.toPolygon(new GeoJsonPolygon("Polygon", List.of(ring))));
        entityManager.persist(field);
    }

    private void machine(
            UUID organizationId, String code, MachineType type, String brand, String model, int year, int powerHp,
            String engineHours, String workingWidthM, String operatorName, String deviceSerial) {
        Machine machine = new Machine(organizationId);
        machine.update(code, type, brand, model, year, powerHp, null,
                new BigDecimal(engineHours), new BigDecimal(workingWidthM), "Datos ficticios de demostración");
        entityManager.persist(machine);

        Operator operator = new Operator(organizationId);
        operator.update(null, operatorName, null, null, null, null);
        entityManager.persist(operator);

        Device device = new Device(organizationId);
        device.update(deviceSerial, "Simulador", null, null);
        entityManager.persist(device);

        Instant now = Instant.now();
        entityManager.persist(new OperatorAssignment(machine, operator, now));
        entityManager.persist(new DeviceInstallation(machine, device, now));
    }

    private static List<Double> position(double longitude, double latitude) {
        return List.of(longitude, latitude);
    }
}
