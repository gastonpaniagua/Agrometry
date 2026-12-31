package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.OperatorAssignment;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperatorAssignmentRepository extends JpaRepository<OperatorAssignment, UUID> {

    Optional<OperatorAssignment> findByMachineIdAndEndedAtIsNull(UUID machineId);

    @EntityGraph(attributePaths = "operator")
    List<OperatorAssignment> findByMachineIdInAndEndedAtIsNull(Collection<UUID> machineIds);

    boolean existsByMachineIdAndEndedAtIsNull(UUID machineId);

    boolean existsByOperatorIdAndEndedAtIsNull(UUID operatorId);

    @EntityGraph(attributePaths = "operator")
    Page<OperatorAssignment> findByMachineIdAndOrganizationIdOrderByStartedAtDesc(
            UUID machineId, UUID organizationId, Pageable pageable);
}
