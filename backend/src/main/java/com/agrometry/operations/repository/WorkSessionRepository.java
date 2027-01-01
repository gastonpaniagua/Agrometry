package com.agrometry.operations.repository;

import com.agrometry.operations.entity.WorkSession;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WorkSessionRepository extends JpaRepository<WorkSession, UUID> {

    Optional<WorkSession> findByWorkOrderIdAndEndedAtIsNull(UUID workOrderId);

    boolean existsByMachineIdAndEndedAtIsNull(UUID machineId);

    @Modifying
    @Query("update WorkSession s set s.workingWidthM = :width where s.workOrderId = :orderId and s.workingWidthM is null")
    void fillMissingWidth(UUID orderId, BigDecimal width);
}
