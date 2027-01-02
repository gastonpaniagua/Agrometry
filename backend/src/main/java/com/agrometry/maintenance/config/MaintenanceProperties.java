package com.agrometry.maintenance.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("agrometry.maintenance")
public record MaintenanceProperties(@NotNull Duration checkInterval) {
}
