package com.agrometry.maintenance.repository;

import com.agrometry.maintenance.entity.MaintenancePlan;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenancePlanRepository extends JpaRepository<MaintenancePlan, UUID> {

    Optional<MaintenancePlan> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
