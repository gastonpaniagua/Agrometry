package com.agrometry.common.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("agrometry.jwt")
public record JwtProperties(
        @NotBlank @Size(min = 32, message = "debe tener al menos 32 caracteres") String secret,
        @NotBlank String issuer,
        @NotNull Duration expiration) {

    @Override
    public String toString() {
        return "JwtProperties[issuer=" + issuer + ", expiration=" + expiration + "]";
    }
}
