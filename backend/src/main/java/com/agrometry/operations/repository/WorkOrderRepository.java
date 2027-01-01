package com.agrometry.operations.repository;

import com.agrometry.operations.entity.WorkOrder;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, UUID> {

    /** Bloquea la fila para que dos cambios de estado simultáneos se evalúen de a uno. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from WorkOrder o where o.id = :id and o.organizationId = :organizationId")
    Optional<WorkOrder> findForUpdate(UUID id, UUID organizationId);
}
