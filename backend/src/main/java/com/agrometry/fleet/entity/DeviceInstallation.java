package com.agrometry.fleet.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "device_installations")
public class DeviceInstallation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "machine_id", nullable = false, updatable = false)
    private Machine machine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false, updatable = false)
    private Device device;

    @Column(name = "installed_at", nullable = false, updatable = false)
    private Instant installedAt;

    @Column(name = "removed_at")
    private Instant removedAt;

    protected DeviceInstallation() {
    }

    public DeviceInstallation(Machine machine, Device device, Instant installedAt) {
        this.organizationId = machine.getOrganizationId();
        this.machine = machine;
        this.device = device;
        this.installedAt = installedAt;
    }

    public void remove(Instant removedAt) {
        this.removedAt = removedAt;
    }

    public UUID getId() {
        return id;
    }

    public Machine getMachine() {
        return machine;
    }

    public Device getDevice() {
        return device;
    }

    public Instant getInstalledAt() {
        return installedAt;
    }

    public Instant getRemovedAt() {
        return removedAt;
    }
}
