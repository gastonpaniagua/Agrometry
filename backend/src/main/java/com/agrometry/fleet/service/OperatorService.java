package com.agrometry.fleet.service;

import com.agrometry.auth.service.UserService;
import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.CreateOperatorRequest;
import com.agrometry.fleet.dto.OperatorResponse;
import com.agrometry.fleet.dto.UpdateOperatorRequest;
import com.agrometry.fleet.entity.Operator;
import com.agrometry.fleet.repository.OperatorAssignmentRepository;
import com.agrometry.fleet.repository.OperatorRepository;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OperatorService {

    private static final Sort BY_NAME = Sort.by("fullName", "id");

    private final OperatorRepository operatorRepository;
    private final OperatorAssignmentRepository assignmentRepository;
    private final UserService userService;
    private final CurrentUser currentUser;

    public OperatorService(
            OperatorRepository operatorRepository,
            OperatorAssignmentRepository assignmentRepository,
            UserService userService,
            CurrentUser currentUser) {
        this.operatorRepository = operatorRepository;
        this.assignmentRepository = assignmentRepository;
        this.userService = userService;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<OperatorResponse> list(boolean includeInactive, int page, int size) {
        return PageResponse.from(operatorRepository
                .search(currentUser.organizationId(), includeInactive, PageRequest.of(page, size, BY_NAME))
                .map(OperatorResponse::from));
    }

    @Transactional(readOnly = true)
    public OperatorResponse get(UUID id) {
        return OperatorResponse.from(findInCurrentOrganization(id));
    }

    @Transactional
    public OperatorResponse create(CreateOperatorRequest request) {
        requireUser(request.userId());
        Operator operator = new Operator(currentUser.organizationId());
        operator.update(
                request.userId(),
                request.fullName().trim(),
                request.internalCode(),
                request.phone(),
                request.email(),
                request.notes());
        return OperatorResponse.from(operatorRepository.saveAndFlush(operator));
    }

    @Transactional
    public OperatorResponse update(UUID id, UpdateOperatorRequest request) {
        Operator operator = findInCurrentOrganization(id);
        requireUser(request.userId());
        if (!request.active() && assignmentRepository.existsByOperatorIdAndEndedAtIsNull(id)) {
            throw new ConflictException("El operador está asignado a una máquina: retiralo antes de darlo de baja");
        }

        operator.update(
                request.userId(),
                request.fullName().trim(),
                request.internalCode(),
                request.phone(),
                request.email(),
                request.notes());
        operator.setActive(request.active());
        return OperatorResponse.from(operator);
    }

    Operator findActiveInCurrentOrganization(UUID id) {
        Operator operator = findInCurrentOrganization(id);
        if (!operator.isActive()) {
            throw new ConflictException("El operador está dado de baja");
        }
        return operator;
    }

    private void requireUser(UUID userId) {
        if (userId != null) {
            userService.requireInCurrentOrganization(userId);
        }
    }

    private Operator findInCurrentOrganization(UUID id) {
        return operatorRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Operador no encontrado"));
    }
}
