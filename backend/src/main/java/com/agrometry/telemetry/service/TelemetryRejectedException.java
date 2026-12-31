package com.agrometry.telemetry.service;

public class TelemetryRejectedException extends RuntimeException {

    public TelemetryRejectedException(String message) {
        super(message);
    }
}
