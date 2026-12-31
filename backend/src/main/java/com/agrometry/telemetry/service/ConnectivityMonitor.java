package com.agrometry.telemetry.service;

import com.agrometry.telemetry.config.TelemetryProperties;
import com.agrometry.telemetry.repository.TelemetryRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ConnectivityMonitor {

    private static final Logger log = LoggerFactory.getLogger(ConnectivityMonitor.class);

    private final TelemetryRepository telemetryRepository;
    private final TelemetryProperties properties;

    public ConnectivityMonitor(TelemetryRepository telemetryRepository, TelemetryProperties properties) {
        this.telemetryRepository = telemetryRepository;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${agrometry.telemetry.connectivity-check-interval}")
    public void markSilentMachinesAsOffline() {
        int updated = telemetryRepository.markOffline(Instant.now().minus(properties.offlineThreshold()));
        if (updated > 0) {
            log.info("{} máquinas pasaron a SIN_COMUNICACION", updated);
        }
    }
}
