package com.agrometry.fleet.service;

import com.agrometry.common.error.ConflictException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.DeviceInstallationResponse;
import com.agrometry.fleet.dto.MachineResponse;
import com.agrometry.fleet.dto.OperatorAssignmentResponse;
import com.agrometry.fleet.entity.Device;
import com.agrometry.fleet.entity.DeviceInstallation;
import com.agrometry.fleet.entity.Machine;
import com.agrometry.fleet.entity.Operator;
import com.agrometry.fleet.entity.OperatorAssignment;
import com.agrometry.fleet.repository.DeviceInstallationRepository;
import com.agrometry.fleet.repository.OperatorAssignmentRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MachineAssignmentService {

    private final MachineService machineService;
    private final OperatorService operatorService;
    private final DeviceService deviceService;
    private final OperatorAssignmentRepository assignmentRepository;
    private final DeviceInstallationRepository installationRepository;
    private final CurrentUser currentUser;

    public MachineAssignmentService(
            MachineService machineService,
            OperatorService operatorService,
            DeviceService deviceService,
            OperatorAssignmentRepository assignmentRepository,
            DeviceInstallationRepository installationRepository,
            CurrentUser currentUser) {
        this.machineService = machineService;
        this.operatorService = operatorService;
        this.deviceService = deviceService;
        this.assignmentRepository = assignmentRepository;
        this.installationRepository = installationRepository;
        this.currentUser = currentUser;
    }

    @Transactional
    public MachineResponse assignOperator(UUID machineId, UUID operatorId) {
        Machine machine = lockActiveMachine(machineId);
        Operator operator = operatorService.findActiveInCurrentOrganization(operatorId);
        Optional<OperatorAssignment> current = assignmentRepository.findByMachineIdAndEndedAtIsNull(machineId);

        boolean alreadyAssigned = current.filter(found -> found.getOperator().getId().equals(operatorId)).isPresent();
        if (!alreadyAssigned) {
            Instant now = Instant.now();
            current.ifPresent(found -> endAssignment(found, now));
            assignmentRepository.saveAndFlush(new OperatorAssignment(machine, operator, now));
        }
        return machineService.toResponse(machine);
    }

    @Transactional
    public MachineResponse releaseOperator(UUID machineId) {
        Machine machine = machineService.lockInCurrentOrganization(machineId);
        assignmentRepository.findByMachineIdAndEndedAtIsNull(machineId)
                .ifPresent(found -> endAssignment(found, Instant.now()));
        return machineService.toResponse(machine);
    }

    @Transactional(readOnly = true)
    public PageResponse<OperatorAssignmentResponse> operatorHistory(UUID machineId, int page, int size) {
        machineService.findInCurrentOrganization(machineId);
        return PageResponse.from(assignmentRepository
                .findByMachineIdAndOrganizationIdOrderByStartedAtDesc(
                        machineId, currentUser.organizationId(), PageRequest.of(page, size))
                .map(OperatorAssignmentResponse::from));
    }

    @Transactional
    public MachineResponse installDevice(UUID machineId, UUID deviceId) {
        Machine machine = lockActiveMachine(machineId);
        Device device = deviceService.findActiveInCurrentOrganization(deviceId);
        Optional<DeviceInstallation> current = installationRepository.findByMachineIdAndRemovedAtIsNull(machineId);

        boolean alreadyInstalled = current.filter(found -> found.getDevice().getId().equals(deviceId)).isPresent();
        if (!alreadyInstalled) {
            if (installationRepository.existsByDeviceIdAndRemovedAtIsNull(deviceId)) {
                throw new ConflictException("El dispositivo ya está instalado en otra máquina");
            }
            Instant now = Instant.now();
            current.ifPresent(found -> removeInstallation(found, now));
            installationRepository.saveAndFlush(new DeviceInstallation(machine, device, now));
        }
        return machineService.toResponse(machine);
    }

    @Transactional
    public MachineResponse removeDevice(UUID machineId) {
        Machine machine = machineService.lockInCurrentOrganization(machineId);
        installationRepository.findByMachineIdAndRemovedAtIsNull(machineId)
                .ifPresent(found -> removeInstallation(found, Instant.now()));
        return machineService.toResponse(machine);
    }

    @Transactional(readOnly = true)
    public PageResponse<DeviceInstallationResponse> deviceHistory(UUID machineId, int page, int size) {
        machineService.findInCurrentOrganization(machineId);
        return PageResponse.from(installationRepository
                .findByMachineIdAndOrganizationIdOrderByInstalledAtDesc(
                        machineId, currentUser.organizationId(), PageRequest.of(page, size))
                .map(DeviceInstallationResponse::from));
    }

    private Machine lockActiveMachine(UUID machineId) {
        Machine machine = machineService.lockInCurrentOrganization(machineId);
        if (!machine.isActive()) {
            throw new ConflictException("La máquina está dada de baja");
        }
        return machine;
    }

    // Hibernate ejecuta los INSERT antes que los UPDATE: sin este flush, el índice único
    // vería dos registros vigentes al reemplazar.
    private void endAssignment(OperatorAssignment assignment, Instant endedAt) {
        assignment.end(endedAt);
        assignmentRepository.flush();
    }

    private void removeInstallation(DeviceInstallation installation, Instant removedAt) {
        installation.remove(removedAt);
        installationRepository.flush();
    }
}
