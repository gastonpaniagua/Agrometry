package com.agrometry.fleet.service;

import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.CreateMachineRequest;
import com.agrometry.fleet.dto.MachineResponse;
import com.agrometry.fleet.dto.UpdateMachineRequest;
import com.agrometry.fleet.entity.DeviceInstallation;
import com.agrometry.fleet.entity.Machine;
import com.agrometry.fleet.entity.OperatorAssignment;
import com.agrometry.fleet.repository.DeviceInstallationRepository;
import com.agrometry.fleet.repository.MachineRepository;
import com.agrometry.fleet.repository.OperatorAssignmentRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MachineService {

    private static final Sort BY_CODE = Sort.by("code");

    private final MachineRepository machineRepository;
    private final OperatorAssignmentRepository assignmentRepository;
    private final DeviceInstallationRepository installationRepository;
    private final CurrentUser currentUser;

    public MachineService(
            MachineRepository machineRepository,
            OperatorAssignmentRepository assignmentRepository,
            DeviceInstallationRepository installationRepository,
            CurrentUser currentUser) {
        this.machineRepository = machineRepository;
        this.assignmentRepository = assignmentRepository;
        this.installationRepository = installationRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<MachineResponse> list(boolean includeInactive, int page, int size) {
        Page<Machine> machines = machineRepository.search(
                currentUser.organizationId(), includeInactive, PageRequest.of(page, size, BY_CODE));

        // Dos consultas para toda la página en lugar de dos por máquina.
        List<UUID> ids = machines.map(Machine::getId).getContent();
        Map<UUID, OperatorAssignment> operators = assignmentRepository.findByMachineIdInAndEndedAtIsNull(ids).stream()
                .collect(Collectors.toMap(assignment -> assignment.getMachine().getId(), Function.identity()));
        Map<UUID, DeviceInstallation> devices = installationRepository.findByMachineIdInAndRemovedAtIsNull(ids).stream()
                .collect(Collectors.toMap(installation -> installation.getMachine().getId(), Function.identity()));

        return PageResponse.from(machines.map(machine ->
                MachineResponse.from(machine, operators.get(machine.getId()), devices.get(machine.getId()))));
    }

    @Transactional(readOnly = true)
    public MachineResponse get(UUID id) {
        return toResponse(findInCurrentOrganization(id));
    }

    @Transactional
    public MachineResponse create(CreateMachineRequest request) {
        String code = normalizeCode(request.code());
        requireAvailableCode(code);

        Machine machine = new Machine(currentUser.organizationId());
        machine.update(
                code,
                request.type(),
                request.brand().trim(),
                request.model().trim(),
                request.manufactureYear(),
                request.powerHp(),
                request.serialNumber(),
                request.engineHours(),
                request.workingWidthM(),
                request.notes());
        return MachineResponse.from(machineRepository.saveAndFlush(machine), null, null);
    }

    @Transactional
    public MachineResponse update(UUID id, UpdateMachineRequest request) {
        Machine machine = lockInCurrentOrganization(id);
        String code = normalizeCode(request.code());
        if (!code.equals(machine.getCode())) {
            requireAvailableCode(code);
        }
        if (!request.active() && hasCurrentAssignments(id)) {
            throw new ConflictException("Retirá el operador y el dispositivo antes de dar de baja la máquina");
        }

        machine.update(
                code,
                request.type(),
                request.brand().trim(),
                request.model().trim(),
                request.manufactureYear(),
                request.powerHp(),
                request.serialNumber(),
                request.engineHours(),
                request.workingWidthM(),
                request.notes());
        machine.setActive(request.active());
        return toResponse(machine);
    }

    MachineResponse toResponse(Machine machine) {
        return MachineResponse.from(
                machine,
                assignmentRepository.findByMachineIdAndEndedAtIsNull(machine.getId()).orElse(null),
                installationRepository.findByMachineIdAndRemovedAtIsNull(machine.getId()).orElse(null));
    }

    Machine lockInCurrentOrganization(UUID id) {
        return machineRepository.findForUpdate(id, currentUser.organizationId()).orElseThrow(MachineService::notFound);
    }

    Machine findInCurrentOrganization(UUID id) {
        return machineRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(MachineService::notFound);
    }

    private boolean hasCurrentAssignments(UUID id) {
        return assignmentRepository.existsByMachineIdAndEndedAtIsNull(id)
                || installationRepository.existsByMachineIdAndRemovedAtIsNull(id);
    }

    private void requireAvailableCode(String code) {
        if (machineRepository.existsByOrganizationIdAndCode(currentUser.organizationId(), code)) {
            throw new ConflictException("Ya existe una máquina con ese código");
        }
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Máquina no encontrada");
    }
}
