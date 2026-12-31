package com.agrometry.fleet.service;

import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.spatial.PolygonMapper;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.CreateFieldRequest;
import com.agrometry.fleet.dto.FieldResponse;
import com.agrometry.fleet.dto.UpdateFieldRequest;
import com.agrometry.fleet.entity.Establishment;
import com.agrometry.fleet.entity.Field;
import com.agrometry.fleet.repository.FieldRepository;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FieldService {

    private static final Sort BY_NAME = Sort.by("name", "id");

    private final FieldRepository fieldRepository;
    private final EstablishmentService establishmentService;
    private final CurrentUser currentUser;

    public FieldService(
            FieldRepository fieldRepository, EstablishmentService establishmentService, CurrentUser currentUser) {
        this.fieldRepository = fieldRepository;
        this.establishmentService = establishmentService;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<FieldResponse> list(UUID establishmentId, boolean includeInactive, int page, int size) {
        return PageResponse.from(fieldRepository
                .search(currentUser.organizationId(), establishmentId, includeInactive, PageRequest.of(page, size, BY_NAME))
                .map(FieldResponse::from));
    }

    @Transactional(readOnly = true)
    public FieldResponse get(UUID id) {
        return FieldResponse.from(findInCurrentOrganization(id));
    }

    @Transactional
    public FieldResponse create(CreateFieldRequest request) {
        Establishment establishment = establishmentService.findActiveInCurrentOrganization(request.establishmentId());
        Field field = new Field(currentUser.organizationId(), establishment);
        field.update(
                request.name().trim(),
                request.currentCrop(),
                request.notes(),
                PolygonMapper.toPolygon(request.boundary()));
        return FieldResponse.from(fieldRepository.saveAndFlush(field));
    }

    @Transactional
    public FieldResponse update(UUID id, UpdateFieldRequest request) {
        Field field = findInCurrentOrganization(id);
        field.update(
                request.name().trim(),
                request.currentCrop(),
                request.notes(),
                PolygonMapper.toPolygon(request.boundary()));
        field.setActive(request.active());

        // El flush recalcula la superficie en la base antes de armar la respuesta.
        return FieldResponse.from(fieldRepository.saveAndFlush(field));
    }

    private Field findInCurrentOrganization(UUID id) {
        return fieldRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado"));
    }
}
