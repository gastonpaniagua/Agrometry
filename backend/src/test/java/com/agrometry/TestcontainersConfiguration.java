package com.agrometry;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    private static final DockerImageName POSTGIS =
            DockerImageName.parse("postgis/postgis:17-3.7").asCompatibleSubstituteFor("postgres");
    private static final String MOSQUITTO = "eclipse-mosquitto:2.1.4-alpine";
    private static final int MQTT_PORT = 1883;

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(POSTGIS);
    }

    /** Usa la misma configuración y los mismos permisos que docker-compose. */
    @Bean
    GenericContainer<?> mosquittoContainer() {
        return new GenericContainer<>(MOSQUITTO)
                .withCopyFileToContainer(MountableFile.forHostPath("../infra/mosquitto"), "/mosquitto/setup")
                .withEnv("MQTT_BACKEND_PASSWORD", IntegrationTest.MQTT_BACKEND_PASSWORD)
                .withEnv("MQTT_SIMULATOR_PASSWORD", IntegrationTest.MQTT_SIMULATOR_PASSWORD)
                .withCommand("sh", "/mosquitto/setup/start.sh")
                .withExposedPorts(MQTT_PORT);
    }

    @Bean
    DynamicPropertyRegistrar mqttProperties(GenericContainer<?> mosquittoContainer) {
        return registry -> {
            registry.add("agrometry.mqtt.uri", () ->
                    "tcp://" + mosquittoContainer.getHost() + ":" + mosquittoContainer.getMappedPort(MQTT_PORT));
            registry.add("agrometry.mqtt.password", () -> IntegrationTest.MQTT_BACKEND_PASSWORD);
        };
    }
}
