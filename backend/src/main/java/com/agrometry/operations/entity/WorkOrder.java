package com.agrometry.operations.entity;

import com.agrometry.common.error.ConflictException;
import com.agrometry.operations.model.WorkOrderStatus;
import com.agrometry.operations.model.WorkTask;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** El avance no se mapea: lo escribe otra tarea con SQL, y guardar la orden lo pisaría con un valor viejo. */
@Entity
@Table(name = "work_orders")
public class WorkOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkTask task;

    @Column(length = 60)
    private String crop;

    @Column(name = "establishment_id", nullable = false)
    private UUID establishmentId;

    @Column(name = "field_id")
    private UUID fieldId;

    @Column(name = "machine_id", nullable = false)
    private UUID machineId;

    @Column(name = "operator_id", nullable = false)
    private UUID operatorId;

    @Column(name = "planned_date")
    private LocalDate plannedDate;

    @Column(length = 1000)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkOrderStatus status = WorkOrderStatus.PENDIENTE;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WorkOrder() {
    }

    public WorkOrder(UUID organizationId) {
        this.organizationId = organizationId;
    }

    public void update(
            WorkTask task,
            String crop,
            UUID establishmentId,
            UUID fieldId,
            UUID machineId,
            UUID operatorId,
            LocalDate plannedDate,
            String notes) {
        this.task = task;
        this.crop = crop;
        this.establishmentId = establishmentId;
        this.fieldId = fieldId;
        this.machineId = machineId;
        this.operatorId = operatorId;
        this.plannedDate = plannedDate;
        this.notes = notes;
    }

    public void changeStatus(WorkOrderStatus next, Instant now) {
        if (!status.canChangeTo(next)) {
            throw new ConflictException("La orden está " + status.name().toLowerCase(Locale.ROOT).replace('_', ' ')
                    + " y no admite ese cambio");
        }
        status = next;
        finishedAt = next.isClosed() ? now : null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getMachineId() {
        return machineId;
    }

    public UUID getOperatorId() {
        return operatorId;
    }

    public WorkOrderStatus getStatus() {
        return status;
    }
}
