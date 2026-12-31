package com.agrometry.maintenance.service;

import com.agrometry.alerts.model.AlertSeverity;
import com.agrometry.alerts.repository.AlertRepository;
import com.agrometry.maintenance.config.MaintenanceProperties;
import com.agrometry.maintenance.model.MaintenancePlanState;
import com.agrometry.maintenance.model.MaintenanceStatus;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaintenanceAlertService {

    private final AlertRepository alertRepository;
    private final MaintenanceProperties properties;

    public MaintenanceAlertService(AlertRepository alertRepository, MaintenanceProperties properties) {
        this.alertRepository = alertRepository;
        this.properties = properties;
    }

    /**
     * Deja la alerta del plan de acuerdo con su estado actual.
     *
     * @param userId quien hizo el cambio; null en la revisión programada
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void sync(MaintenancePlanState plan, UUID userId) {
        MaintenanceStatus status = plan.dueOn(properties.today()).status();
        if (!plan.monitored() || status == MaintenanceStatus.AL_DIA) {
            alertRepository.resolveMaintenance(plan.id(), userId, Instant.now());
            return;
        }
        AlertSeverity severity =
                status == MaintenanceStatus.VENCIDO ? AlertSeverity.CRITICA : AlertSeverity.ADVERTENCIA;
        alertRepository.raiseMaintenance(
                plan.organizationId(), plan.machineId(), plan.id(), severity, Instant.now());
    }
}
