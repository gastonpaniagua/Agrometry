package com.agrometry.alerts.service;

import com.agrometry.alerts.dto.AlertRuleResponse;
import com.agrometry.alerts.dto.UpdateAlertRuleRequest;
import com.agrometry.alerts.model.AlertRule;
import com.agrometry.alerts.model.AlertRuleSource;
import com.agrometry.alerts.model.AlertType;
import com.agrometry.alerts.repository.AlertConditionRepository;
import com.agrometry.alerts.repository.AlertRepository;
import com.agrometry.alerts.repository.AlertRuleRepository;
import com.agrometry.common.error.InvalidRequestException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.fleet.service.MachineService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sin máquina, las operaciones se aplican a la regla general de la organización. */
@Service
public class AlertRuleService {

    private final AlertRuleRepository ruleRepository;
    private final AlertRepository alertRepository;
    private final AlertConditionRepository conditionRepository;
    private final MachineService machineService;
    private final CurrentUser currentUser;

    public AlertRuleService(
            AlertRuleRepository ruleRepository,
            AlertRepository alertRepository,
            AlertConditionRepository conditionRepository,
            MachineService machineService,
            CurrentUser currentUser) {
        this.ruleRepository = ruleRepository;
        this.alertRepository = alertRepository;
        this.conditionRepository = conditionRepository;
        this.machineService = machineService;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<AlertRuleResponse> list(UUID machineId) {
        requireOwnMachine(machineId);
        return ruleRepository.findEffective(currentUser.organizationId(), machineId).values().stream()
                .map(AlertRuleResponse::from)
                .toList();
    }

    @Transactional
    public AlertRuleResponse update(AlertType type, UUID machineId, UpdateAlertRuleRequest request) {
        requireRule(type);
        requireOwnMachine(machineId);
        if (type.isMeasured() && (request.threshold() == null || request.minDurationSeconds() == null)) {
            throw new InvalidRequestException("Esta regla necesita un umbral y una duración");
        }
        ruleRepository.save(currentUser.organizationId(), machineId, new AlertRule(
                type,
                type.isMeasured() ? request.threshold() : null,
                type.isMeasured() ? request.minDurationSeconds() : null,
                request.severity(),
                request.enabled(),
                machineId == null ? AlertRuleSource.ORGANIZACION : AlertRuleSource.MAQUINA));
        return applyChange(type, machineId);
    }

    /** Vuelve a la regla de la organización o, si no hay, a la inicial. */
    @Transactional
    public AlertRuleResponse reset(AlertType type, UUID machineId) {
        requireRule(type);
        requireOwnMachine(machineId);
        ruleRepository.delete(currentUser.organizationId(), machineId, type);
        return applyChange(type, machineId);
    }

    /** Una regla desactivada deja de evaluarse, así que sus alertas activas nunca se cerrarían solas. */
    private AlertRuleResponse applyChange(AlertType type, UUID machineId) {
        UUID organizationId = currentUser.organizationId();
        for (UUID alertedMachineId : alertRepository.findMachinesWithActive(organizationId, type)) {
            if (!ruleRepository.findEffective(organizationId, alertedMachineId).get(type).enabled()) {
                alertRepository.resolveAutomatically(alertedMachineId, type, Instant.now());
                conditionRepository.reset(alertedMachineId, type);
            }
        }
        return AlertRuleResponse.from(ruleRepository.findEffective(organizationId, machineId).get(type));
    }

    private static void requireRule(AlertType type) {
        if (!type.hasRule()) {
            throw new InvalidRequestException("Los avisos de mantenimiento se configuran en los planes de cada máquina");
        }
    }

    private void requireOwnMachine(UUID machineId) {
        if (machineId != null) {
            machineService.get(machineId);
        }
    }
}
