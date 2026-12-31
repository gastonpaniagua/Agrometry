package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.Device;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DeviceRepository extends JpaRepository<Device, UUID> {

    Optional<Device> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<Device> findByOrganizationIdAndSerialNumberAndActiveTrue(UUID organizationId, String serialNumber);

    boolean existsByOrganizationIdAndSerialNumber(UUID organizationId, String serialNumber);

    @Query("""
            select d from Device d
            where d.organizationId = :organizationId
              and (:includeInactive = true or d.active = true)
            """)
    Page<Device> search(UUID organizationId, boolean includeInactive, Pageable pageable);
}
