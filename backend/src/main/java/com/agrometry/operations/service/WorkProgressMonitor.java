package com.agrometry.operations.service;

import com.agrometry.common.time.BusinessTimeProperties;
import com.agrometry.operations.config.OperationsProperties;
import com.agrometry.operations.repository.WorkProgressRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Recalcula desde cero en lugar de ir sumando: así un dato atrasado o fuera de orden queda en su lugar
 * del recorrido sin un tratamiento especial.
 */
@Component
public class WorkProgressMonitor {

    private static final Logger log = LoggerFactory.getLogger(WorkProgressMonitor.class);
    private static final Duration SAVE_MARGIN = Duration.ofSeconds(30);

    private final WorkProgressRepository progressRepository;
    private final OperationsProperties properties;
    private final BusinessTimeProperties timeProperties;

    public WorkProgressMonitor(
            WorkProgressRepository progressRepository,
            OperationsProperties properties,
            BusinessTimeProperties timeProperties) {
        this.progressRepository = progressRepository;
        this.properties = properties;
        this.timeProperties = timeProperties;
    }

    @Scheduled(fixedDelayString = "${agrometry.operations.progress-interval}")
    public void updateProgress() {
        Instant finishedSince = Instant.now().minus(properties.lateDataWindow());
        progressRepository.findOutdated(finishedSince, SAVE_MARGIN).forEach(this::updateProgress);
    }

    /** Una orden que falla no impide actualizar las demás. */
    private void updateProgress(UUID orderId) {
        try {
            progressRepository.updateProgress(
                    orderId, properties.maxTrackGap(), timeProperties.zone(), Instant.now());
        } catch (DataAccessException exception) {
            log.error("No se pudo calcular el avance de la orden {}", orderId, exception);
        }
    }
}
