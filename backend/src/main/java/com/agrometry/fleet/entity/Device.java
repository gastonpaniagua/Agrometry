package com.agrometry.fleet.entity;

import com.agrometry.common.persistence.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "devices")
public class Device extends TenantEntity {

    @Column(name = "serial_number", nullable = false, length = 60)
    private String serialNumber;

    @Column(length = 60)
    private String model;

    @Column(name = "firmware_version", length = 40)
    private String firmwareVersion;

    @Column(length = 1000)
    private String notes;

    protected Device() {
    }

    public Device(UUID organizationId) {
        super(organizationId);
    }

    public void update(
            String serialNumber,
            String model,
            String firmwareVersion,
            String notes) {
        this.serialNumber = serialNumber;
        this.model = model;
        this.firmwareVersion = firmwareVersion;
        this.notes = notes;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public String getModel() {
        return model;
    }

    public String getFirmwareVersion() {
        return firmwareVersion;
    }

    public String getNotes() {
        return notes;
    }
}
