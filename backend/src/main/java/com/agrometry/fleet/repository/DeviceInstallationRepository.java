package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.DeviceInstallation;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DeviceInstallationRepository extends JpaRepository<DeviceInstallation, UUID> {

    Optional<DeviceInstallation> findByMachineIdAndRemovedAtIsNull(UUID machineId);

    @EntityGraph(attributePaths = "device")
    List<DeviceInstallation> findByMachineIdInAndRemovedAtIsNull(Collection<UUID> machineIds);

    boolean existsByMachineIdAndRemovedAtIsNull(UUID machineId);

    boolean existsByDeviceIdAndRemovedAtIsNull(UUID deviceId);

    @Query("""
            select i.machine.id from DeviceInstallation i
            where i.device.id = :deviceId
              and i.installedAt <= :instant
              and (i.removedAt is null or i.removedAt > :instant)
            """)
    Optional<UUID> findMachineIdAt(UUID deviceId, Instant instant);

    @EntityGraph(attributePaths = "device")
    Page<DeviceInstallation> findByMachineIdAndOrganizationIdOrderByInstalledAtDesc(
            UUID machineId, UUID organizationId, Pageable pageable);
}
