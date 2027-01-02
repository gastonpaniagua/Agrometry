package com.agrometry.maintenance.service;

import com.agrometry.common.error.InvalidRequestException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.time.BusinessTimeProperties;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.service.MachineService;
import com.agrometry.maintenance.dto.CreateMaintenanceRecordRequest;
import com.agrometry.maintenance.dto.MaintenanceRecordResponse;
import com.agrometry.maintenance.entity.MaintenancePlan;
import com.agrometry.maintenance.entity.MaintenanceRecord;
import com.agrometry.maintenance.repository.MaintenanceQueryRepository;
import com.agrometry.maintenance.repository.MaintenanceRecordRepository;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaintenanceRecordService {

    private final MaintenanceRecordRepository recordRepository;
    private final MaintenanceQueryRepository queryRepository;
    private final MaintenancePlanService planService;
    private final MaintenanceAlertService alertService;
    private final MachineService machineService;
    private final BusinessTimeProperties timeProperties;
    private final CurrentUser currentUser;

    public MaintenanceRecordService(
            MaintenanceRecordRepository recordRepository,
            MaintenanceQueryRepository queryRepository,
            MaintenancePlanService planService,
            MaintenanceAlertService alertService,
            MachineService machineService,
            BusinessTimeProperties timeProperties,
            CurrentUser currentUser) {
        this.recordRepository = recordRepository;
        this.queryRepository = queryRepository;
        this.planService = planService;
        this.alertService = alertService;
        this.machineService = machineService;
        this.timeProperties = timeProperties;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<MaintenanceRecordResponse> list(UUID machineId, int page, int size) {
        if (machineId != null) {
            machineService.get(machineId);
        }
        return PageResponse.from(queryRepository.findRecords(
                currentUser.organizationId(), machineId, PageRequest.of(page, size)));
    }

    @Transactional
    public MaintenanceRecordResponse create(CreateMaintenanceRecordRequest request) {
        machineService.get(request.machineId());
        MaintenancePlan plan =
                request.planId() == null ? null : planService.findInCurrentOrganization(request.planId());
        if (plan != null && !plan.getMachineId().equals(request.machineId())) {
            throw new InvalidRequestException("El plan es de otra máquina");
        }
        if (request.serviceDate().isAfter(timeProperties.today())) {
            throw new InvalidRequestException("La fecha del servicio no puede ser futura");
        }
        if ((request.cost() == null) != (request.currency() == null)) {
            throw new InvalidRequestException("El costo y la moneda van juntos");
        }

        UUID organizationId = currentUser.organizationId();
        MaintenanceRecord record = recordRepository.saveAndFlush(new MaintenanceRecord(
                organizationId,
                request.machineId(),
                request.planId(),
                describe(request, plan),
                request.serviceDate(),
                request.engineHours(),
                blankToNull(request.parts()),
                request.cost(),
                request.currency(),
                currentUser.id()));
        if (plan != null) {
            alertService.sync(queryRepository.findPlan(organizationId, plan.getId()), currentUser.id());
        }
        return queryRepository.findRecord(organizationId, record.getId());
    }

    private static String describe(CreateMaintenanceRecordRequest request, MaintenancePlan plan) {
        String description = blankToNull(request.description());
        if (description != null) {
            return description;
        }
        if (plan == null) {
            throw new InvalidRequestException("Describí el trabajo realizado");
        }
        return plan.getName();
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
