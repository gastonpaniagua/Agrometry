package com.agrometry.telemetry.service;

import com.agrometry.telemetry.config.TelemetryProperties;
import com.agrometry.telemetry.event.MachineWentOfflineEvent;
import com.agrometry.telemetry.repository.TelemetryRepository;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ConnectivityMonitor {

    private static final Logger log = LoggerFactory.getLogger(ConnectivityMonitor.class);

    private final TelemetryRepository telemetryRepository;
    private final TelemetryProperties properties;
    private final ApplicationEventPublisher eventPublisher;

    public ConnectivityMonitor(
            TelemetryRepository telemetryRepository,
            TelemetryProperties properties,
            ApplicationEventPublisher eventPublisher) {
        this.telemetryRepository = telemetryRepository;
        this.properties = properties;
        this.eventPublisher = eventPublisher;
    }

    @Scheduled(fixedDelayString = "${agrometry.telemetry.connectivity-check-interval}")
    @Transactional
    public void markSilentMachinesAsOffline() {
        List<MachineWentOfflineEvent> offline =
                telemetryRepository.markOffline(Instant.now().minus(properties.offlineThreshold()));
        offline.forEach(eventPublisher::publishEvent);
        if (!offline.isEmpty()) {
            log.info("{} máquinas pasaron a SIN_COMUNICACION", offline.size());
        }
    }
}
