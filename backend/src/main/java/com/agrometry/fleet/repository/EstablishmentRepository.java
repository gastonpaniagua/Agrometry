package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.Establishment;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EstablishmentRepository extends JpaRepository<Establishment, UUID> {

    @EntityGraph(attributePaths = "client")
    Optional<Establishment> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @EntityGraph(attributePaths = "client")
    @Query("""
            select e from Establishment e
            where e.organizationId = :organizationId
              and (:clientId is null or e.client.id = :clientId)
              and (:includeInactive = true or e.active = true)
            """)
    Page<Establishment> search(UUID organizationId, UUID clientId, boolean includeInactive, Pageable pageable);
}
