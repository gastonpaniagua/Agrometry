package com.agrometry.telemetry.service;

import com.agrometry.common.error.InvalidRequestException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.telemetry.dto.FleetOverviewResponse;
import com.agrometry.telemetry.dto.MachineStatusResponse;
import com.agrometry.telemetry.dto.TelemetryEventResponse;
import com.agrometry.telemetry.dto.TelemetrySeriesResponse;
import com.agrometry.telemetry.dto.TrackPointResponse;
import com.agrometry.telemetry.repository.TelemetryQueryRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TelemetryQueryService {

    private static final Duration MAX_RANGE = Duration.ofHours(24);
    private static final int MAX_TRACK_POINTS = 2_000;
    private static final int MAX_SERIES_POINTS = 300;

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

    public List<TrackPointResponse> track(UUID machineId, Instant from, Instant to) {
        requireValidRange(from, to);
        status(machineId);
        return queryRepository.findTrack(currentUser.organizationId(), machineId, from, to, MAX_TRACK_POINTS);
    }

    public TelemetrySeriesResponse series(UUID machineId, Instant from, Instant to) {
        requireValidRange(from, to);
        status(machineId);
        long intervalSeconds = Math.ceilDiv(Duration.between(from, to).toMillis(), MAX_SERIES_POINTS * 1_000L);
        return new TelemetrySeriesResponse(
                intervalSeconds,
                queryRepository.findSeries(currentUser.organizationId(), machineId, from, to, intervalSeconds));
    }

    private static void requireValidRange(Instant from, Instant to) {
        if (!from.isBefore(to)) {
            throw new InvalidRequestException("La fecha inicial debe ser anterior a la final");
        }
        if (Duration.between(from, to).compareTo(MAX_RANGE) > 0) {
            throw new InvalidRequestException("El período no puede superar las " + MAX_RANGE.toHours() + " horas");
        }
    }

    public FleetOverviewResponse overview() {
        return FleetOverviewResponse.from(queryRepository.findActiveMachinesStatus(currentUser.organizationId()));
    }
}
