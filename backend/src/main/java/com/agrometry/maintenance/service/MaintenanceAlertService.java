package com.agrometry.maintenance.service;

import com.agrometry.alerts.model.AlertSeverity;
import com.agrometry.alerts.repository.AlertRepository;
import com.agrometry.common.time.BusinessTimeProperties;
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
    private final BusinessTimeProperties timeProperties;

    public MaintenanceAlertService(AlertRepository alertRepository, BusinessTimeProperties timeProperties) {
        this.alertRepository = alertRepository;
        this.timeProperties = timeProperties;
    }

    /**
     * Deja la alerta del plan de acuerdo con su estado actual.
     *
     * @param userId quien hizo el cambio; null en la revisión programada
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void sync(MaintenancePlanState plan, UUID userId) {
        MaintenanceStatus status = plan.dueOn(timeProperties.today()).status();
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
