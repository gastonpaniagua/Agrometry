package com.agrometry.demo;

import com.agrometry.auth.entity.Organization;
import com.agrometry.auth.entity.Role;
import com.agrometry.auth.entity.User;
import com.agrometry.auth.repository.OrganizationRepository;
import com.agrometry.auth.repository.UserRepository;
import com.agrometry.common.spatial.GeoJsonPolygon;
import com.agrometry.common.spatial.PolygonMapper;
import com.agrometry.common.time.BusinessTimeProperties;
import com.agrometry.fleet.entity.Client;
import com.agrometry.fleet.entity.Device;
import com.agrometry.fleet.entity.DeviceInstallation;
import com.agrometry.fleet.entity.Establishment;
import com.agrometry.fleet.entity.Field;
import com.agrometry.fleet.entity.Machine;
import com.agrometry.fleet.entity.MachineType;
import com.agrometry.fleet.entity.Operator;
import com.agrometry.fleet.entity.OperatorAssignment;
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
    private final BusinessTimeProperties timeProperties;
    private final DemoWorkOrderSeeder workOrderSeeder;
    private final DemoEngineDataSeeder engineDataSeeder;
    private final String adminPassword;

    public DemoDataSeeder(
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EntityManager entityManager,
            MaintenanceQueryRepository maintenanceQueryRepository,
            BusinessTimeProperties timeProperties,
            DemoWorkOrderSeeder workOrderSeeder,
            DemoEngineDataSeeder engineDataSeeder,
            @Value("${agrometry.demo.admin-password}") String adminPassword) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.entityManager = entityManager;
        this.maintenanceQueryRepository = maintenanceQueryRepository;
        this.timeProperties = timeProperties;
        this.workOrderSeeder = workOrderSeeder;
        this.engineDataSeeder = engineDataSeeder;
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
        User admin = userRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
        seedMaintenance(admin);
        workOrderSeeder.seed(admin.getOrganization().getId());
        engineDataSeeder.complete(admin.getOrganization().getId());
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
                position(-64.1927934, -33.0791575), position(-64.1935230, -33.0819819), position(-64.1927934, -33.0821259),
                position(-64.1932655, -33.0843566), position(-64.1939951, -33.0846084), position(-64.1946817, -33.0873967),
                position(-64.1883732, -33.0886380), position(-64.1861845, -33.0802909), position(-64.1927934, -33.0791575)));
        field(north, "Lote 2", "Soja", List.of(
                position(-64.1834597, -33.0703254), position(-64.1883732, -33.0886380), position(-64.1769365, -33.0910141),
                position(-64.1760135, -33.0872505), position(-64.1763354, -33.0870211), position(-64.1762227, -33.0865444),
                position(-64.1759062, -33.0856135), position(-64.1762174, -33.0851414), position(-64.1768719, -33.0851414),
                position(-64.1775585, -33.0852764), position(-64.1780951, -33.0850156), position(-64.1782453, -33.0846558),
                position(-64.1777303, -33.0829468), position(-64.1768720, -33.0825510), position(-64.1766574, -33.0823891),
                position(-64.1767432, -33.0820293), position(-64.1773655, -33.0817954), position(-64.1778590, -33.0816695),
                position(-64.1784276, -33.0811399), position(-64.1785778, -33.0809240), position(-64.1784276, -33.0807351),
                position(-64.1783095, -33.0805103), position(-64.1784383, -33.0795028), position(-64.1781486, -33.0791790),
                position(-64.1775049, -33.0786482), position(-64.1765500, -33.0787292), position(-64.1761852, -33.0790440),
                position(-64.1759599, -33.0797007), position(-64.1759599, -33.0803034), position(-64.1758634, -33.0805103),
                position(-64.1741468, -33.0802764), position(-64.1726877, -33.0745986), position(-64.1715934, -33.0747965),
                position(-64.1710140, -33.0725116), position(-64.1834597, -33.0703254)));

        Establishment east = establishment(organizationId, "Estancia La Norteña", "La Esperanza", "Marcos Juárez, Córdoba");
        field(east, "Lote A", "Trigo", List.of(
                position(-62.1619105, -32.7310858), position(-62.1633053, -32.7367208), position(-62.1551085, -32.7381114),
                position(-62.1548295, -32.7372265), position(-62.1467614, -32.7337228), position(-62.1481562, -32.7335421),
                position(-62.1493363, -32.7340479), position(-62.1502805, -32.7338311), position(-62.1500015, -32.7331990),
                position(-62.1619105, -32.7310858)));
        field(east, "Lote B", "Soja", List.of(
                position(-62.1363545, -32.7295686), position(-62.1391440, -32.7409828), position(-62.1310330, -32.7423914),
                position(-62.1282435, -32.7310135), position(-62.1363545, -32.7295686)));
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
        return timeProperties.today().minusDays(days);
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
