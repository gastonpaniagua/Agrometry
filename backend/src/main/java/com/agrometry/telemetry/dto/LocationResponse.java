package com.agrometry.telemetry.dto;

import java.time.Instant;

public record LocationResponse(double latitude, double longitude, Instant measuredAt) {
}
