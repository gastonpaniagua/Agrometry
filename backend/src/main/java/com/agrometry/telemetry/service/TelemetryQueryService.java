package com.agrometry.telemetry.service;

import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.telemetry.dto.FleetOverviewResponse;
import com.agrometry.telemetry.dto.MachineStatusResponse;
import com.agrometry.telemetry.dto.TelemetryEventResponse;
import com.agrometry.telemetry.repository.TelemetryQueryRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TelemetryQueryService {

    private final TelemetryQueryRepository queryRepository;
    private final CurrentUser currentUser;

    public TelemetryQueryService(TelemetryQueryRepository queryRepository, CurrentUser currentUser) {
        this.queryRepository = queryRepository;
        this.currentUser = currentUser;
    }

    public MachineStatusResponse status(UUID machineId) {
        return queryRepository.findStatus(currentUser.organizationId(), machineId)
                .orElseThrow(() -> new ResourceNotFoundException("Máquina no encontrada"));
    }

    /** El rango incluye "from" y excluye "to"; ambos son opcionales. */
    public PageResponse<TelemetryEventResponse> history(UUID machineId, Instant from, Instant to, int page, int size) {
        // Sin esto, una máquina ajena devolvería una lista vacía en lugar de 404.
        status(machineId);
        return PageResponse.from(queryRepository.findHistory(
                currentUser.organizationId(),
                machineId,
                from == null ? Instant.EPOCH : from,
                to == null ? Instant.now().plus(Duration.ofDays(1)) : to,
                PageRequest.of(page, size)));
    }

    public FleetOverviewResponse overview() {
        return FleetOverviewResponse.from(queryRepository.findActiveMachinesStatus(currentUser.organizationId()));
    }
}
