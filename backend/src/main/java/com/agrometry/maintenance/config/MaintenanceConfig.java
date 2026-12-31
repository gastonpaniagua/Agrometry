package com.agrometry.maintenance.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(MaintenanceProperties.class)
public class MaintenanceConfig {
}
