package com.agrometry.common.security;

import java.util.Optional;
import java.util.UUID;

/** La implementa el módulo de usuarios, para que la configuración común no dependa de él. */
public interface ActiveUserLookup {

    /** Vacío si el usuario no existe, está inactivo o pertenece a otra organización. */
    Optional<String> findActiveRole(UUID userId, UUID organizationId);
}
