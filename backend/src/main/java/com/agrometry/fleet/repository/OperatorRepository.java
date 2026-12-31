package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.Operator;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OperatorRepository extends JpaRepository<Operator, UUID> {

    Optional<Operator> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Query("""
            select o from Operator o
            where o.organizationId = :organizationId
              and (:includeInactive = true or o.active = true)
            """)
    Page<Operator> search(UUID organizationId, boolean includeInactive, Pageable pageable);
}
