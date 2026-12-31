package com.agrometry.fleet.repository;

import com.agrometry.fleet.entity.Field;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FieldRepository extends JpaRepository<Field, UUID> {

    @EntityGraph(attributePaths = "establishment")
    Optional<Field> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @EntityGraph(attributePaths = "establishment")
    @Query("""
            select f from Field f
            where f.organizationId = :organizationId
              and (:establishmentId is null or f.establishment.id = :establishmentId)
              and (:includeInactive = true or f.active = true)
            """)
    Page<Field> search(UUID organizationId, UUID establishmentId, boolean includeInactive, Pageable pageable);

    /** ST_Covers incluye el borde del lote y aprovecha el índice GiST. */
    @Query(nativeQuery = true, value = """
            select exists (
                select 1 from fields
                where organization_id = :organizationId
                  and active
                  and ST_Covers(boundary, ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)))
            """)
    boolean existsActiveContaining(UUID organizationId, double latitude, double longitude);
}
