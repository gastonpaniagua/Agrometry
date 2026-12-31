package com.agrometry.telemetry.dto;

import com.agrometry.telemetry.model.OperationalStatus;
import java.time.Instant;

/** Los puntos de tramos distintos no deben unirse: entre ellos hubo un período sin datos. */
public record TrackPointResponse(
        int segment,
        Instant measuredAt,
        double latitude,
        double longitude,
        Double speedKmh,
        OperationalStatus operationalStatus) {
}
