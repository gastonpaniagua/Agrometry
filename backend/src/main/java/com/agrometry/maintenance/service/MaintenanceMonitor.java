package com.agrometry.maintenance.service;

import com.agrometry.maintenance.repository.MaintenanceQueryRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Los planes también vencen sin que nadie haga nada: por el paso de los días o por el horómetro. */
@Component
public class MaintenanceMonitor {

    private final MaintenanceQueryRepository queryRepository;
    private final MaintenanceAlertService alertService;

    public MaintenanceMonitor(MaintenanceQueryRepository queryRepository, MaintenanceAlertService alertService) {
        this.queryRepository = queryRepository;
        this.alertService = alertService;
    }

    @Scheduled(fixedDelayString = "${agrometry.maintenance.check-interval}")
    @Transactional
    public void checkPlans() {
        queryRepository.findPlansToCheck().forEach(plan -> alertService.sync(plan, null));
    }
}
