package com.agrometry.maintenance.entity;

import com.agrometry.common.persistence.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "maintenance_plans")
public class MaintenancePlan extends TenantEntity {

    @Column(name = "machine_id", nullable = false, updatable = false)
    private UUID machineId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "interval_hours")
    private Integer intervalHours;

    @Column(name = "interval_days")
    private Integer intervalDays;

    @Column(name = "start_date", nullable = false, updatable = false)
    private LocalDate startDate;

    @Column(name = "start_hours", nullable = false, updatable = false, precision = 10, scale = 1)
    private BigDecimal startHours;

    protected MaintenancePlan() {
    }

    public MaintenancePlan(UUID organizationId, UUID machineId, LocalDate startDate, BigDecimal startHours) {
        super(organizationId);
        this.machineId = machineId;
        this.startDate = startDate;
        this.startHours = startHours;
    }

    public void update(String name, Integer intervalHours, Integer intervalDays) {
        this.name = name;
        this.intervalHours = intervalHours;
        this.intervalDays = intervalDays;
    }

    public UUID getMachineId() {
        return machineId;
    }

    public String getName() {
        return name;
    }
}
