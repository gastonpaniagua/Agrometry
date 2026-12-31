package com.agrometry.telemetry.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("agrometry.mqtt")
public record MqttProperties(
        @NotBlank String uri,
        @NotBlank String username,
        @NotBlank String password,
        @NotBlank String clientId,
        @NotBlank String topic) {

    @Override
    public String toString() {
        return "MqttProperties[uri=" + uri + ", username=" + username + ", clientId=" + clientId + "]";
    }
}
