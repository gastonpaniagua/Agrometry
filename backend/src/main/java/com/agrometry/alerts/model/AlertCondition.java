package com.agrometry.alerts.model;

import java.math.BigDecimal;

public enum AlertCondition {
    MAYOR_QUE,
    MENOR_QUE;

    public boolean isMet(BigDecimal value, BigDecimal threshold) {
        int comparison = value.compareTo(threshold);
        return this == MAYOR_QUE ? comparison > 0 : comparison < 0;
    }
}
