package com.agrometry.maintenance.service;

import com.agrometry.common.error.InvalidRequestException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.time.BusinessTimeProperties;
import com.agrometry.fleet.service.MachineService;
import com.agrometry.maintenance.dto.CreateMaintenancePlanRequest;
import com.agrometry.maintenance.dto.MaintenancePlanResponse;
import com.agrometry.maintenance.dto.UpdateMaintenancePlanRequest;
import com.agrometry.maintenance.entity.MaintenancePlan;
import com.agrometry.maintenance.model.MaintenancePlanState;
import com.agrometry.maintenance.repository.MaintenancePlanRepository;
import com.agrometry.maintenance.repository.MaintenanceQueryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaintenancePlanService {

    private static final Comparator<MaintenancePlanResponse> MOST_URGENT_FIRST =
            Comparator.comparing(MaintenancePlanResponse::progressPct).reversed()
                    .thenComparing(MaintenancePlanResponse::machineCode)
                    .thenComparing(MaintenancePlanResponse::name);

    private final MaintenancePlanRepository planRepository;
    private final MaintenanceQueryRepository queryRepository;
    private final MaintenanceAlertService alertService;
    private final MachineService machineService;
    private final BusinessTimeProperties timeProperties;
    private final CurrentUser currentUser;

    public MaintenancePlanService(
            MaintenancePlanRepository planRepository,
            MaintenanceQueryRepository queryRepository,
            MaintenanceAlertService alertService,
            MachineService machineService,
            BusinessTimeProperties timeProperties,
            CurrentUser currentUser) {
        this.planRepository = planRepository;
        this.queryRepository = queryRepository;
        this.alertService = alertService;
        this.machineService = machineService;
        this.timeProperties = timeProperties;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<MaintenancePlanResponse> list(UUID machineId, boolean includeInactive) {
        if (machineId != null) {
            // Sin esto, una máquina ajena devolvería una lista vacía en lugar de 404.
            machineService.get(machineId);
        }
        LocalDate today = timeProperties.today();
        return queryRepository.findPlans(currentUser.organizationId(), machineId, includeInactive).stream()
                .map(plan -> MaintenancePlanResponse.from(plan, today))
                .sorted(MOST_URGENT_FIRST)
                .toList();
    }

    @Transactional
    public MaintenancePlanResponse create(CreateMaintenancePlanRequest request) {
        machineService.get(request.machineId());
        requireInterval(request.intervalHours(), request.intervalDays());
        LocalDate today = timeProperties.today();
        LocalDate startDate = request.lastServiceDate() == null ? today : request.lastServiceDate();
        if (startDate.isAfter(today)) {
            throw new InvalidRequestException("La fecha del último servicio no puede ser futura");
        }
        BigDecimal startHours = request.lastServiceHours() == null
                ? queryRepository.findCurrentHours(currentUser.organizationId(), request.machineId())
                : request.lastServiceHours();

        MaintenancePlan plan =
                new MaintenancePlan(currentUser.organizationId(), request.machineId(), startDate, startHours);
        plan.update(request.name().trim(), request.intervalHours(), request.intervalDays());
        return saveAndSync(plan);
    }

    @Transactional
    public MaintenancePlanResponse update(UUID id, UpdateMaintenancePlanRequest request) {
        MaintenancePlan plan = findInCurrentOrganization(id);
        requireInterval(request.intervalHours(), request.intervalDays());
        plan.update(request.name().trim(), request.intervalHours(), request.intervalDays());
        plan.setActive(request.active());
        return saveAndSync(plan);
    }

    MaintenancePlan findInCurrentOrganization(UUID id) {
        return planRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Plan de mantenimiento no encontrado"));
    }

    private MaintenancePlanResponse saveAndSync(MaintenancePlan plan) {
        planRepository.saveAndFlush(plan);
        MaintenancePlanState state = queryRepository.findPlan(currentUser.organizationId(), plan.getId());
        alertService.sync(state, currentUser.id());
        return MaintenancePlanResponse.from(state, timeProperties.today());
    }

    private static void requireInterval(Integer intervalHours, Integer intervalDays) {
        if (intervalHours == null && intervalDays == null) {
            throw new InvalidRequestException("El plan necesita un intervalo en horas, en días o ambos");
        }
    }
}
