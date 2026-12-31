package com.agrometry.alerts.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param maxMeasurementAge antigüedad máxima al recibirla para que una medición pueda generar alertas
 * @param maxMeasurementGap tiempo sin datos a partir del cual una condición deja de considerarse continua
 */
@Validated
@ConfigurationProperties("agrometry.alerts")
public record AlertProperties(@NotNull Duration maxMeasurementAge, @NotNull Duration maxMeasurementGap) {
}
