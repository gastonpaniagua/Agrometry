package com.agrometry.alerts.service;

import com.agrometry.alerts.dto.AlertResponse;
import com.agrometry.alerts.model.AlertStatus;
import com.agrometry.alerts.model.AlertType;
import com.agrometry.alerts.repository.AlertConditionRepository;
import com.agrometry.alerts.repository.AlertRepository;
import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.service.MachineService;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertService {

    private final AlertRepository alertRepository;
    private final AlertConditionRepository conditionRepository;
    private final MachineService machineService;
    private final CurrentUser currentUser;

    public AlertService(
            AlertRepository alertRepository,
            AlertConditionRepository conditionRepository,
            MachineService machineService,
            CurrentUser currentUser) {
        this.alertRepository = alertRepository;
        this.conditionRepository = conditionRepository;
        this.machineService = machineService;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<AlertResponse> list(AlertStatus status, UUID machineId, int page, int size) {
        if (machineId != null) {
            // Sin esto, una máquina ajena devolvería una lista vacía en lugar de 404.
            machineService.get(machineId);
        }
        return PageResponse.from(alertRepository.search(
                currentUser.organizationId(), status, machineId, PageRequest.of(page, size)));
    }

    @Transactional
    public AlertResponse resolve(UUID id) {
        AlertResponse alert = find(id);
        if (alert.type() == AlertType.MANTENIMIENTO) {
            // Cerrarla a mano no serviría: el plan sigue vencido y volvería a avisar en la próxima revisión.
            throw new ConflictException("Esta alerta se resuelve al registrar el servicio");
        }
        if (!alertRepository.resolveManually(currentUser.organizationId(), id, currentUser.id(), Instant.now())) {
            throw new ConflictException("La alerta ya estaba resuelta");
        }
        // Si el problema sigue, vuelve a avisar recién cuando se cumpla otra vez la duración mínima.
        conditionRepository.reset(alert.machineId(), alert.type());
        return find(id);
    }

    private AlertResponse find(UUID id) {
        return alertRepository.findById(currentUser.organizationId(), id)
                .orElseThrow(() -> new ResourceNotFoundException("Alerta no encontrada"));
    }
}
