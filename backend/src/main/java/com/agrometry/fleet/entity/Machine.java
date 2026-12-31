package com.agrometry.fleet.entity;

import com.agrometry.common.persistence.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "machines")
public class Machine extends TenantEntity {

    @Column(nullable = false, length = 40)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MachineType type;

    @Column(nullable = false, length = 60)
    private String brand;

    @Column(nullable = false, length = 60)
    private String model;

    @Column(name = "manufacture_year")
    private Integer manufactureYear;

    @Column(name = "power_hp")
    private Integer powerHp;

    @Column(name = "serial_number", length = 60)
    private String serialNumber;

    @Column(name = "engine_hours", nullable = false, precision = 10, scale = 1)
    private BigDecimal engineHours;

    @Column(name = "working_width_m", precision = 5, scale = 2)
    private BigDecimal workingWidthM;

    @Column(length = 1000)
    private String notes;

    protected Machine() {
    }

    public Machine(UUID organizationId) {
        super(organizationId);
    }

    public void update(
            String code,
            MachineType type,
            String brand,
            String model,
            Integer manufactureYear,
            Integer powerHp,
            String serialNumber,
            BigDecimal engineHours,
            BigDecimal workingWidthM,
            String notes) {
        this.code = code;
        this.type = type;
        this.brand = brand;
        this.model = model;
        this.manufactureYear = manufactureYear;
        this.powerHp = powerHp;
        this.serialNumber = serialNumber;
        this.engineHours = engineHours;
        this.workingWidthM = workingWidthM;
        this.notes = notes;
    }

    public String getCode() {
        return code;
    }

    public MachineType getType() {
        return type;
    }

    public String getBrand() {
        return brand;
    }

    public String getModel() {
        return model;
    }

    public Integer getManufactureYear() {
        return manufactureYear;
    }

    public Integer getPowerHp() {
        return powerHp;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public BigDecimal getEngineHours() {
        return engineHours;
    }

    public BigDecimal getWorkingWidthM() {
        return workingWidthM;
    }

    public String getNotes() {
        return notes;
    }
}
