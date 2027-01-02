package com.agrometry.common.time;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(BusinessTimeProperties.class)
public class BusinessTimeConfig {
}
