package com.agrometry.auth.config;

import com.github.benmanes.caffeine.cache.Ticker;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LoginAttemptConfig {

    @Bean
    Ticker loginAttemptTicker() {
        return Ticker.systemTicker();
    }
}
