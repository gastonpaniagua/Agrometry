package com.agrometry.analytics.service;

import com.agrometry.analytics.repository.DailyUsageRepository;
import com.agrometry.common.time.BusinessTimeProperties;
import com.agrometry.operations.config.OperationsProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Recalcula enteros los días con eventos nuevos, así los datos atrasados no necesitan un tratamiento especial. */
@Component
public class DailyUsageMonitor {

    /** Un evento puede confirmarse después que otro de id mayor: se vuelven a mirar los últimos. */
    private static final int EVENT_ID_MARGIN = 1_000;

    private final DailyUsageRepository usageRepository;
    private final OperationsProperties operationsProperties;
    private final BusinessTimeProperties timeProperties;

    public DailyUsageMonitor(
            DailyUsageRepository usageRepository,
            OperationsProperties operationsProperties,
            BusinessTimeProperties timeProperties) {
        this.usageRepository = usageRepository;
        this.operationsProperties = operationsProperties;
        this.timeProperties = timeProperties;
    }

    /** Usa el mismo corte que las hectáreas, para que litros y superficie cubran los mismos tramos. */
    @Scheduled(fixedDelayString = "${agrometry.analytics.usage-interval}")
    @Transactional
    public void refresh() {
        long lastEventId = usageRepository.lockLastEventId();
        long maxEventId = usageRepository.findMaxEventId();
        usageRepository
                .findChangedDays(lastEventId - EVENT_ID_MARGIN, timeProperties.zone(), operationsProperties.maxTrackGap())
                .forEach(day -> usageRepository.recalculate(
                        day, timeProperties.zone(), operationsProperties.maxTrackGap()));
        usageRepository.saveLastEventId(maxEventId);
    }
}
