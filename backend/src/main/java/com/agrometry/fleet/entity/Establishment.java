package com.agrometry.fleet.entity;

import com.agrometry.common.persistence.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "establishments")
public class Establishment extends TenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 120)
    private String locality;

    @Column(length = 1000)
    private String notes;

    protected Establishment() {
    }

    public Establishment(UUID organizationId) {
        super(organizationId);
    }

    public void update(Client client, String name, String locality, String notes) {
        this.client = client;
        this.name = name;
        this.locality = locality;
        this.notes = notes;
    }

    public Client getClient() {
        return client;
    }

    public String getName() {
        return name;
    }

    public String getLocality() {
        return locality;
    }

    public String getNotes() {
        return notes;
    }
}
