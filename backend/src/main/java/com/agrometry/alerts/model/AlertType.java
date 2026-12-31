package com.agrometry.alerts.model;

import com.agrometry.telemetry.dto.TelemetryPayload;
import java.math.BigDecimal;
import java.util.function.Function;

/** Los umbrales iniciales son ilustrativos: los reales dependen del manual de cada máquina. */
public enum AlertType {
    TEMPERATURA_MOTOR(
            TelemetryPayload::engineTemperatureC, AlertCondition.MAYOR_QUE, "105", 60, AlertSeverity.CRITICA, false),
    COMBUSTIBLE_BAJO(
            TelemetryPayload::fuelLevelPct, AlertCondition.MENOR_QUE, "15", 60, AlertSeverity.ADVERTENCIA, false),
    PRESION_ACEITE(
            TelemetryPayload::oilPressureBar, AlertCondition.MENOR_QUE, "1", 10, AlertSeverity.CRITICA, true),
    TENSION_BATERIA(
            TelemetryPayload::batteryVoltage, AlertCondition.MENOR_QUE, "12.5", 60, AlertSeverity.ADVERTENCIA, true),
    SIN_COMUNICACION(AlertSeverity.ADVERTENCIA),
    /** Sin regla: depende de los planes de cada máquina. */
    MANTENIMIENTO;

    private final Function<TelemetryPayload, BigDecimal> sensor;
    private final AlertCondition condition;
    private final boolean requiresRunningEngine;
    private final AlertRule initialRule;

    AlertType() {
        this.sensor = null;
        this.condition = null;
        this.requiresRunningEngine = false;
        this.initialRule = null;
    }

    AlertType(AlertSeverity severity) {
        this.sensor = null;
        this.condition = null;
        this.requiresRunningEngine = false;
        this.initialRule = new AlertRule(this, null, null, severity, true, AlertRuleSource.INICIAL);
    }

    AlertType(
            Function<TelemetryPayload, BigDecimal> sensor,
            AlertCondition condition,
            String threshold,
            int minDurationSeconds,
            AlertSeverity severity,
            boolean requiresRunningEngine) {
        this.sensor = sensor;
        this.condition = condition;
        this.requiresRunningEngine = requiresRunningEngine;
        this.initialRule = new AlertRule(
                this, new BigDecimal(threshold), minDurationSeconds, severity, true, AlertRuleSource.INICIAL);
    }

    public boolean isMeasured() {
        return sensor != null;
    }

    public BigDecimal valueIn(TelemetryPayload payload) {
        return sensor.apply(payload);
    }

    public AlertCondition condition() {
        return condition;
    }

    /** Con el motor apagado, la presión de aceite es cero y la batería no carga: no son fallas. */
    public boolean requiresRunningEngine() {
        return requiresRunningEngine;
    }

    public boolean hasRule() {
        return initialRule != null;
    }

    public AlertRule initialRule() {
        return initialRule;
    }
}
