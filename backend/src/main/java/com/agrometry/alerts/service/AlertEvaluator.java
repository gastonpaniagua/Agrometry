package com.agrometry.alerts.service;

import com.agrometry.alerts.config.AlertProperties;
import com.agrometry.alerts.model.AlertRule;
import com.agrometry.alerts.model.AlertType;
import com.agrometry.alerts.repository.AlertConditionRepository;
import com.agrometry.alerts.repository.AlertRepository;
import com.agrometry.alerts.repository.AlertRuleRepository;
import com.agrometry.fleet.service.DeviceTrackingService;
import com.agrometry.telemetry.dto.TelemetryPayload;
import com.agrometry.telemetry.event.MachineWentOfflineEvent;
import com.agrometry.telemetry.event.TelemetryStoredEvent;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AlertEvaluator {

    private final AlertRuleRepository ruleRepository;
    private final AlertConditionRepository conditionRepository;
    private final AlertRepository alertRepository;
    private final DeviceTrackingService deviceTrackingService;
    private final AlertProperties properties;

    public AlertEvaluator(
            AlertRuleRepository ruleRepository,
            AlertConditionRepository conditionRepository,
            AlertRepository alertRepository,
            DeviceTrackingService deviceTrackingService,
            AlertProperties properties) {
        this.ruleRepository = ruleRepository;
        this.conditionRepository = conditionRepository;
        this.alertRepository = alertRepository;
        this.deviceTrackingService = deviceTrackingService;
        this.properties = properties;
    }

    /**
     * Corre después de guardar la telemetría y en otra transacción: una falla en las reglas no puede
     * hacer perder una medición. Si se pierde una evaluación, la compensa el siguiente mensaje.
     */
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onTelemetryStored(TelemetryStoredEvent event) {
        if (event.communicatingMachineId() != null) {
            alertRepository.resolveAutomatically(
                    event.communicatingMachineId(), AlertType.SIN_COMUNICACION, event.receivedAt());
        }
        if (event.latest() && isRecent(event)) {
            ruleRepository.findEffective(event.organizationId(), event.machineId()).values().stream()
                    .filter(rule -> rule.enabled() && rule.type().isMeasured())
                    .forEach(rule -> evaluate(event.organizationId(), event.machineId(), rule, event.payload()));
        }
    }

    /**
     * Comparte la transacción con el cambio de conectividad: ese cambio ocurre una sola vez,
     * así que si fallara la alerta tiene que deshacerse para reintentar los dos.
     */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onMachineWentOffline(MachineWentOfflineEvent event) {
        AlertRule rule = ruleRepository.findEffective(event.organizationId(), event.machineId())
                .get(AlertType.SIN_COMUNICACION);
        // Sin dispositivo instalado, el silencio es esperable.
        if (rule.enabled() && deviceTrackingService.hasInstalledDevice(event.machineId())) {
            alertRepository.raise(
                    event.organizationId(), event.machineId(), rule, null, event.lastCommunicationAt(), Instant.now());
        }
    }

    /** Un equipo que recupera señal puede enviar en orden datos viejos: ser el último no alcanza. */
    private boolean isRecent(TelemetryStoredEvent event) {
        return Duration.between(event.payload().measuredAt(), event.receivedAt())
                .compareTo(properties.maxMeasurementAge()) <= 0;
    }

    private void evaluate(UUID organizationId, UUID machineId, AlertRule rule, TelemetryPayload payload) {
        AlertType type = rule.type();
        BigDecimal value = type.valueIn(payload);
        if (value == null) {
            return;
        }
        if (type.requiresRunningEngine()) {
            if (payload.engineRpm() == null) {
                return;
            }
            if (payload.engineRpm().signum() == 0) {
                conditionRepository.reset(machineId, type);
                return;
            }
        }

        Instant measuredAt = payload.measuredAt();
        boolean breached = type.condition().isMet(value, rule.threshold());
        conditionRepository.record(
                        organizationId, machineId, type, breached, value, measuredAt, properties.maxMeasurementGap())
                .filter(state -> Duration.between(state.since(), measuredAt).toMillis()
                        >= rule.minDurationSeconds() * 1_000L)
                .ifPresent(state -> {
                    if (breached) {
                        alertRepository.raise(
                                organizationId, machineId, rule, state.extremeValue(), state.since(), measuredAt);
                    } else {
                        alertRepository.resolveAutomatically(machineId, type, measuredAt);
                    }
                });
    }
}
