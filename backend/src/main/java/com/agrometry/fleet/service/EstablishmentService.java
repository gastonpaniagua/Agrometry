package com.agrometry.fleet.service;

import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.CreateEstablishmentRequest;
import com.agrometry.fleet.dto.EstablishmentResponse;
import com.agrometry.fleet.dto.UpdateEstablishmentRequest;
import com.agrometry.fleet.entity.Client;
import com.agrometry.fleet.entity.Establishment;
import com.agrometry.fleet.repository.EstablishmentRepository;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EstablishmentService {

    private static final Sort BY_NAME = Sort.by("name", "id");

    private final EstablishmentRepository establishmentRepository;
    private final ClientService clientService;
    private final CurrentUser currentUser;

    public EstablishmentService(
            EstablishmentRepository establishmentRepository, ClientService clientService, CurrentUser currentUser) {
        this.establishmentRepository = establishmentRepository;
        this.clientService = clientService;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<EstablishmentResponse> list(UUID clientId, boolean includeInactive, int page, int size) {
        return PageResponse.from(establishmentRepository
                .search(currentUser.organizationId(), clientId, includeInactive, PageRequest.of(page, size, BY_NAME))
                .map(EstablishmentResponse::from));
    }

    @Transactional(readOnly = true)
    public EstablishmentResponse get(UUID id) {
        return EstablishmentResponse.from(findInCurrentOrganization(id));
    }

    @Transactional
    public EstablishmentResponse create(CreateEstablishmentRequest request) {
        Client client = clientService.findActiveInCurrentOrganization(request.clientId());
        Establishment establishment = new Establishment(currentUser.organizationId());
        establishment.update(client, request.name().trim(), request.locality(), request.notes());
        return EstablishmentResponse.from(establishmentRepository.saveAndFlush(establishment));
    }

    @Transactional
    public EstablishmentResponse update(UUID id, UpdateEstablishmentRequest request) {
        Establishment establishment = findInCurrentOrganization(id);
        Client client = establishment.getClient().getId().equals(request.clientId())
                ? establishment.getClient()
                : clientService.findActiveInCurrentOrganization(request.clientId());

        establishment.update(client, request.name().trim(), request.locality(), request.notes());
        establishment.setActive(request.active());
        return EstablishmentResponse.from(establishment);
    }

    Establishment findActiveInCurrentOrganization(UUID id) {
        Establishment establishment = findInCurrentOrganization(id);
        if (!establishment.isActive()) {
            throw new ConflictException("El establecimiento está dado de baja");
        }
        return establishment;
    }

    private Establishment findInCurrentOrganization(UUID id) {
        return establishmentRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Establecimiento no encontrado"));
    }
}
