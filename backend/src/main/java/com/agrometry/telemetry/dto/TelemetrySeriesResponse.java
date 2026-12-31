package com.agrometry.telemetry.dto;

import java.util.List;

/** Los intervalos sin mediciones no se incluyen. */
public record TelemetrySeriesResponse(long intervalSeconds, List<TelemetrySeriesPointResponse> points) {
}
