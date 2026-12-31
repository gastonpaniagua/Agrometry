package com.agrometry.fleet.entity;

import com.agrometry.common.persistence.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "clients")
public class Client extends TenantEntity {

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "tax_id", length = 20)
    private String taxId;

    @Column(name = "contact_name", length = 120)
    private String contactName;

    @Column(length = 40)
    private String phone;

    @Column(length = 254)
    private String email;

    @Column(length = 1000)
    private String notes;

    protected Client() {
    }

    public Client(UUID organizationId) {
        super(organizationId);
    }

    public void update(String name, String taxId, String contactName, String phone, String email, String notes) {
        this.name = name;
        this.taxId = taxId;
        this.contactName = contactName;
        this.phone = phone;
        this.email = email;
        this.notes = notes;
    }

    public String getName() {
        return name;
    }

    public String getTaxId() {
        return taxId;
    }

    public String getContactName() {
        return contactName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getNotes() {
        return notes;
    }
}
