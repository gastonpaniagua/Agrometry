package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.Client;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClientRepository extends JpaRepository<Client, UUID> {

    Optional<Client> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Query("""
            select c from Client c
            where c.organizationId = :organizationId
              and (:includeInactive = true or c.active = true)
            """)
    Page<Client> search(UUID organizationId, boolean includeInactive, Pageable pageable);
}
