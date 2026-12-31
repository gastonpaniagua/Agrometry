package com.agrometry.maintenance.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param zone los servicios tienen fecha y no hora: en UTC, el día cambiaría a las 21 de Argentina
 */
@Validated
@ConfigurationProperties("agrometry.maintenance")
public record MaintenanceProperties(@NotNull Duration checkInterval, @NotNull ZoneId zone) {

    public LocalDate today() {
        return LocalDate.now(zone);
    }
}
