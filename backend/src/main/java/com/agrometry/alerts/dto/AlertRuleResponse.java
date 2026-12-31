package com.agrometry.alerts.dto;

import com.agrometry.alerts.model.AlertCondition;
import com.agrometry.alerts.model.AlertRule;
import com.agrometry.alerts.model.AlertRuleSource;
import com.agrometry.alerts.model.AlertSeverity;
import com.agrometry.alerts.model.AlertType;
import java.math.BigDecimal;

public record AlertRuleResponse(
        AlertType type,
        AlertCondition condition,
        BigDecimal threshold,
        Integer minDurationSeconds,
        AlertSeverity severity,
        boolean enabled,
        AlertRuleSource source) {

    public static AlertRuleResponse from(AlertRule rule) {
        return new AlertRuleResponse(
                rule.type(),
                rule.type().condition(),
                rule.threshold(),
                rule.minDurationSeconds(),
                rule.severity(),
                rule.enabled(),
                rule.source());
    }
}
