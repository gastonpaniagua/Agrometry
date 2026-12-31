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
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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
    private final String adminPassword;

    public DemoDataSeeder(
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EntityManager entityManager,
            @Value("${agrometry.demo.admin-password}") String adminPassword) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.entityManager = entityManager;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmail(ADMIN_EMAIL)) {
            log.info("Los datos de demo ya estaban cargados");
            return;
        }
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
