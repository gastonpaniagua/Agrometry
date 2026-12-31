package com.agrometry.fleet.entity;

import com.agrometry.common.persistence.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;
import org.locationtech.jts.geom.Polygon;

@Entity
@Table(name = "fields")
public class Field extends TenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "establishment_id", nullable = false, updatable = false)
    private Establishment establishment;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "current_crop", length = 60)
    private String currentCrop;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false, columnDefinition = "geometry(Polygon, 4326)")
    private Polygon boundary;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "area_hectares", insertable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal areaHectares;

    protected Field() {
    }

    public Field(UUID organizationId, Establishment establishment) {
        super(organizationId);
        this.establishment = establishment;
    }

    public void update(String name, String currentCrop, String notes, Polygon boundary) {
        this.name = name;
        this.currentCrop = currentCrop;
        this.notes = notes;
        this.boundary = boundary;
    }

    public Establishment getEstablishment() {
        return establishment;
    }

    public String getName() {
        return name;
    }

    public String getCurrentCrop() {
        return currentCrop;
    }

    public String getNotes() {
        return notes;
    }

    public Polygon getBoundary() {
        return boundary;
    }

    public BigDecimal getAreaHectares() {
        return areaHectares;
    }
}
