package com.agrometry.maintenance.entity;

import com.agrometry.maintenance.model.Currency;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "maintenance_records")
public class MaintenanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "machine_id", nullable = false, updatable = false)
    private UUID machineId;

    @Column(name = "plan_id", updatable = false)
    private UUID planId;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "engine_hours", nullable = false, precision = 10, scale = 1)
    private BigDecimal engineHours;

    @Column(length = 500)
    private String parts;

    @Column(precision = 14, scale = 2)
    private BigDecimal cost;

    @Enumerated(EnumType.STRING)
    @Column(length = 3)
    private Currency currency;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MaintenanceRecord() {
    }

    public MaintenanceRecord(
            UUID organizationId,
            UUID machineId,
            UUID planId,
            String description,
            LocalDate serviceDate,
            BigDecimal engineHours,
            String parts,
            BigDecimal cost,
            Currency currency,
            UUID createdBy) {
        this.organizationId = organizationId;
        this.machineId = machineId;
        this.planId = planId;
        this.description = description;
        this.serviceDate = serviceDate;
        this.engineHours = engineHours;
        this.parts = parts;
        this.cost = cost;
        this.currency = currency;
        this.createdBy = createdBy;
    }

    public UUID getId() {
        return id;
    }
}
