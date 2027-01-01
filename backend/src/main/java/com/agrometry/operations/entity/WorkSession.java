package com.agrometry.operations.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "work_sessions")
public class WorkSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "work_order_id", nullable = false, updatable = false)
    private UUID workOrderId;

    @Column(name = "machine_id", nullable = false, updatable = false)
    private UUID machineId;

    @Column(name = "working_width_m", updatable = false, precision = 5, scale = 2)
    private BigDecimal workingWidthM;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    protected WorkSession() {
    }

    public WorkSession(WorkOrder order, BigDecimal workingWidthM, Instant startedAt) {
        this.organizationId = order.getOrganizationId();
        this.workOrderId = order.getId();
        this.machineId = order.getMachineId();
        this.workingWidthM = workingWidthM;
        this.startedAt = startedAt;
    }

    public void end(Instant endedAt) {
        this.endedAt = endedAt;
    }
}
