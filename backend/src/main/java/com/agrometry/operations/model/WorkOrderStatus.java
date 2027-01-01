package com.agrometry.operations.model;

import java.util.Set;

public enum WorkOrderStatus {
    PENDIENTE,
    EN_CURSO,
    PAUSADA,
    TERMINADA,
    CANCELADA;

    public boolean canChangeTo(WorkOrderStatus next) {
        return switch (this) {
            case PENDIENTE -> Set.of(EN_CURSO, CANCELADA).contains(next);
            case EN_CURSO -> Set.of(PAUSADA, TERMINADA, CANCELADA).contains(next);
            case PAUSADA -> Set.of(EN_CURSO, TERMINADA, CANCELADA).contains(next);
            case TERMINADA, CANCELADA -> false;
        };
    }

    public boolean isClosed() {
        return this == TERMINADA || this == CANCELADA;
    }
}
