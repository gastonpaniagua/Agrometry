package com.agrometry.fleet.service;

import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.ClientResponse;
import com.agrometry.fleet.dto.CreateClientRequest;
import com.agrometry.fleet.dto.UpdateClientRequest;
import com.agrometry.fleet.entity.Client;
import com.agrometry.fleet.repository.ClientRepository;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientService {

    private static final Sort BY_NAME = Sort.by("name", "id");

    private final ClientRepository clientRepository;
    private final CurrentUser currentUser;

    public ClientService(ClientRepository clientRepository, CurrentUser currentUser) {
        this.clientRepository = clientRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientResponse> list(boolean includeInactive, int page, int size) {
        return PageResponse.from(clientRepository
                .search(currentUser.organizationId(), includeInactive, PageRequest.of(page, size, BY_NAME))
                .map(ClientResponse::from));
    }

    @Transactional(readOnly = true)
    public ClientResponse get(UUID id) {
        return ClientResponse.from(findInCurrentOrganization(id));
    }

    @Transactional
    public ClientResponse create(CreateClientRequest request) {
        Client client = new Client(currentUser.organizationId());
        client.update(
                request.name().trim(),
                request.taxId(),
                request.contactName(),
                request.phone(),
                request.email(),
                request.notes());
        return ClientResponse.from(clientRepository.saveAndFlush(client));
    }

    @Transactional
    public ClientResponse update(UUID id, UpdateClientRequest request) {
        Client client = findInCurrentOrganization(id);
        client.update(
                request.name().trim(),
                request.taxId(),
                request.contactName(),
                request.phone(),
                request.email(),
                request.notes());
        client.setActive(request.active());
        return ClientResponse.from(client);
    }

    Client findActiveInCurrentOrganization(UUID id) {
        Client client = findInCurrentOrganization(id);
        if (!client.isActive()) {
            throw new ConflictException("El cliente está dado de baja");
        }
        return client;
    }

    private Client findInCurrentOrganization(UUID id) {
        return clientRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));
    }
}
