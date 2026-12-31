package com.agrometry.telemetry.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("agrometry.telemetry")
public record TelemetryProperties(
        @NotNull Duration offlineThreshold,
        @NotNull Duration connectivityCheckInterval) {
}
