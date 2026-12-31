package com.agrometry.fleet.service;

import com.agrometry.fleet.repository.FieldRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta espacial para la telemetría, que llega por MQTT y no tiene un usuario autenticado. */
@Service
public class FieldLocationService {

    private final FieldRepository fieldRepository;

    public FieldLocationService(FieldRepository fieldRepository) {
        this.fieldRepository = fieldRepository;
    }

    @Transactional(readOnly = true)
    public boolean isInsideActiveField(UUID organizationId, double latitude, double longitude) {
        return fieldRepository.existsActiveContaining(organizationId, latitude, longitude);
    }
}
