package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.Machine;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MachineRepository extends JpaRepository<Machine, UUID> {

    Optional<Machine> findByIdAndOrganizationId(UUID id, UUID organizationId);

    /** Bloquea la fila para que dos asignaciones simultáneas sobre la misma máquina no se pisen. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Machine m where m.id = :id and m.organizationId = :organizationId")
    Optional<Machine> findForUpdate(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);

    @Query("""
            select m from Machine m
            where m.organizationId = :organizationId
              and (:includeInactive = true or m.active = true)
            """)
    Page<Machine> search(UUID organizationId, boolean includeInactive, Pageable pageable);
}
