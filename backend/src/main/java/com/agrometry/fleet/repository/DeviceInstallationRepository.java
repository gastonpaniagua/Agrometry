package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.DeviceInstallation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceInstallationRepository extends JpaRepository<DeviceInstallation, UUID> {

    Optional<DeviceInstallation> findByMachineIdAndRemovedAtIsNull(UUID machineId);

    @EntityGraph(attributePaths = "device")
    List<DeviceInstallation> findByMachineIdInAndRemovedAtIsNull(Collection<UUID> machineIds);

    boolean existsByMachineIdAndRemovedAtIsNull(UUID machineId);

    boolean existsByDeviceIdAndRemovedAtIsNull(UUID deviceId);

    @EntityGraph(attributePaths = "device")
    Page<DeviceInstallation> findByMachineIdAndOrganizationIdOrderByInstalledAtDesc(
            UUID machineId, UUID organizationId, Pageable pageable);
}
