package com.agrometry.operations.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param maxTrackGap no se unen dos puntos más separados: entre ellos no se sabe por dónde anduvo
 * @param lateDataWindow cuánto se sigue recalculando una orden terminada, por los datos atrasados
 */
@Validated
@ConfigurationProperties("agrometry.operations")
public record OperationsProperties(
        @NotNull Duration progressInterval,
        @NotNull Duration maxTrackGap,
        @NotNull Duration lateDataWindow) {
}
