package com.agrometry.operations.service;

import com.agrometry.auth.entity.Role;
import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.InvalidRequestException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.FieldResponse;
import com.agrometry.fleet.dto.MachineResponse;
import com.agrometry.fleet.service.EstablishmentService;
import com.agrometry.fleet.service.FieldService;
import com.agrometry.fleet.service.MachineService;
import com.agrometry.fleet.service.OperatorService;
import com.agrometry.operations.dto.WorkOrderRequest;
import com.agrometry.operations.dto.WorkOrderResponse;
import com.agrometry.operations.entity.WorkOrder;
import com.agrometry.operations.entity.WorkSession;
import com.agrometry.operations.model.WorkOrderStatus;
import com.agrometry.operations.model.WorkTask;
import com.agrometry.operations.repository.WorkOrderQueryRepository;
import com.agrometry.operations.repository.WorkOrderRepository;
import com.agrometry.operations.repository.WorkSessionRepository;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkOrderService {

    private final WorkOrderRepository orderRepository;
    private final WorkSessionRepository sessionRepository;
    private final WorkOrderQueryRepository queryRepository;
    private final EstablishmentService establishmentService;
    private final FieldService fieldService;
    private final MachineService machineService;
    private final OperatorService operatorService;
    private final CurrentUser currentUser;

    public WorkOrderService(
            WorkOrderRepository orderRepository,
            WorkSessionRepository sessionRepository,
            WorkOrderQueryRepository queryRepository,
            EstablishmentService establishmentService,
            FieldService fieldService,
            MachineService machineService,
            OperatorService operatorService,
            CurrentUser currentUser) {
        this.orderRepository = orderRepository;
        this.sessionRepository = sessionRepository;
        this.queryRepository = queryRepository;
        this.establishmentService = establishmentService;
        this.fieldService = fieldService;
        this.machineService = machineService;
        this.operatorService = operatorService;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<WorkOrderResponse> list(Set<WorkOrderStatus> statuses, int page, int size) {
        Set<WorkOrderStatus> filter =
                statuses == null || statuses.isEmpty() ? EnumSet.allOf(WorkOrderStatus.class) : statuses;
        return PageResponse.from(
                queryRepository.find(currentUser.organizationId(), filter, PageRequest.of(page, size)));
    }

    @Transactional
    public WorkOrderResponse create(WorkOrderRequest request) {
        return updateAndSave(new WorkOrder(currentUser.organizationId()), request);
    }

    @Transactional
    public WorkOrderResponse update(UUID id, WorkOrderRequest request) {
        WorkOrder order = lockInCurrentOrganization(id);
        if (order.getStatus() != WorkOrderStatus.PENDIENTE) {
            throw new ConflictException("Solo se pueden editar las órdenes pendientes");
        }
        return updateAndSave(order, request);
    }

    /** También reanuda una orden pausada. */
    @Transactional
    public WorkOrderResponse start(UUID id) {
        WorkOrder order = lockToOperate(id);
        Instant now = Instant.now();
        order.changeStatus(WorkOrderStatus.EN_CURSO, now);

        MachineResponse machine = machineService.get(order.getMachineId());
        requireActive(machine.active(), "La máquina está dada de baja");
        if (sessionRepository.existsByMachineIdAndEndedAtIsNull(machine.id())) {
            throw new ConflictException("La máquina ya está trabajando en otra orden");
        }
        if (machine.workingWidthM() != null) {
            // Si el ancho faltaba y se cargó durante una pausa, vale también para lo ya recorrido.
            sessionRepository.fillMissingWidth(id, machine.workingWidthM());
        }
        sessionRepository.save(new WorkSession(order, machine.workingWidthM(), now));
        return saveAndRead(order);
    }

    @Transactional
    public WorkOrderResponse pause(UUID id) {
        return stop(lockToOperate(id), WorkOrderStatus.PAUSADA);
    }

    @Transactional
    public WorkOrderResponse finish(UUID id) {
        return stop(lockToOperate(id), WorkOrderStatus.TERMINADA);
    }

    @Transactional
    public WorkOrderResponse cancel(UUID id) {
        return stop(lockInCurrentOrganization(id), WorkOrderStatus.CANCELADA);
    }

    private WorkOrderResponse stop(WorkOrder order, WorkOrderStatus next) {
        Instant now = Instant.now();
        order.changeStatus(next, now);
        sessionRepository.findByWorkOrderIdAndEndedAtIsNull(order.getId()).ifPresent(session -> session.end(now));
        return saveAndRead(order);
    }

    private WorkOrderResponse updateAndSave(WorkOrder order, WorkOrderRequest request) {
        requireActive(establishmentService.get(request.establishmentId()).active(),
                "El establecimiento está dado de baja");
        requireActive(machineService.get(request.machineId()).active(), "La máquina está dada de baja");
        requireActive(operatorService.get(request.operatorId()).active(), "El operador está dado de baja");
        if (request.fieldId() != null) {
            FieldResponse field = fieldService.get(request.fieldId());
            requireActive(field.active(), "El lote está dado de baja");
            if (!field.establishmentId().equals(request.establishmentId())) {
                throw new InvalidRequestException("El lote no pertenece a ese establecimiento");
            }
        } else if (request.task() != WorkTask.TRANSPORTE) {
            throw new InvalidRequestException("Elegí el lote: solo un transporte puede no tenerlo");
        }

        order.update(
                request.task(),
                request.crop(),
                request.establishmentId(),
                request.fieldId(),
                request.machineId(),
                request.operatorId(),
                request.plannedDate(),
                request.notes());
        return saveAndRead(order);
    }

    /** El flush deja los cambios a la vista de la consulta, que usa SQL. */
    private WorkOrderResponse saveAndRead(WorkOrder order) {
        orderRepository.saveAndFlush(order);
        return queryRepository.findById(order.getOrganizationId(), order.getId());
    }

    private WorkOrder lockToOperate(UUID id) {
        WorkOrder order = lockInCurrentOrganization(id);
        if (currentUser.hasRole(Role.OPERATOR.name())
                && !currentUser.id().equals(operatorService.get(order.getOperatorId()).userId())) {
            throw new AccessDeniedException("La orden es de otro operador");
        }
        return order;
    }

    private WorkOrder lockInCurrentOrganization(UUID id) {
        return orderRepository.findForUpdate(id, currentUser.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Orden de trabajo no encontrada"));
    }

    private static void requireActive(boolean active, String message) {
        if (!active) {
            throw new ConflictException(message);
        }
    }
}
