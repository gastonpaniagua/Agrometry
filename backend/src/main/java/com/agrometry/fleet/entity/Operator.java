package com.agrometry.fleet.entity;

import com.agrometry.common.persistence.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "operators")
public class Operator extends TenantEntity {

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "internal_code", length = 40)
    private String internalCode;

    @Column(length = 40)
    private String phone;

    @Column(length = 254)
    private String email;

    @Column(length = 1000)
    private String notes;

    protected Operator() {
    }

    public Operator(UUID organizationId) {
        super(organizationId);
    }

    public void update(
            UUID userId,
            String fullName,
            String internalCode,
            String phone,
            String email,
            String notes) {
        this.userId = userId;
        this.fullName = fullName;
        this.internalCode = internalCode;
        this.phone = phone;
        this.email = email;
        this.notes = notes;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getInternalCode() {
        return internalCode;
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
