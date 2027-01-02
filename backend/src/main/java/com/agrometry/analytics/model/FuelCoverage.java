package com.agrometry.analytics.model;

/** Cuánto del tiempo con motor encendido tiene medición de consumo. */
public enum FuelCoverage {
    COMPLETA,
    PARCIAL,
    SIN_DATOS;

    /** Tolera alguna medición suelta sin consumo, que casi no cambia los litros. */
    private static final double COMPLETE_SHARE = 0.95;

    public static FuelCoverage of(double measuredSeconds, double engineSeconds) {
        if (measuredSeconds <= 0) {
            return SIN_DATOS;
        }
        return measuredSeconds >= engineSeconds * COMPLETE_SHARE ? COMPLETA : PARCIAL;
    }
}
