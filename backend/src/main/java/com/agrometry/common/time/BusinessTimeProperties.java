package com.agrometry.common.time;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param zone define a qué día pertenece cada dato: en UTC, el día cambiaría a las 21 de Argentina
 */
@Validated
@ConfigurationProperties("agrometry.time")
public record BusinessTimeProperties(@NotNull ZoneId zone) {

    public LocalDate today() {
        return LocalDate.now(zone);
    }
}
