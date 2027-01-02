package com.agrometry.analytics.model;

/**
 * @param fuelMeasuredSeconds parte del tiempo con motor encendido en la que se midió el consumo
 */
public record EngineUsage(
        double workingSeconds,
        double transportSeconds,
        double idleSeconds,
        double fuelMeasuredSeconds,
        double fuelLiters) {

    public static final EngineUsage NONE = new EngineUsage(0, 0, 0, 0, 0);

    public double engineSeconds() {
        return workingSeconds + transportSeconds + idleSeconds;
    }

    public FuelCoverage fuelCoverage() {
        return FuelCoverage.of(fuelMeasuredSeconds, engineSeconds());
    }

    public EngineUsage plus(EngineUsage other) {
        return new EngineUsage(
                workingSeconds + other.workingSeconds,
                transportSeconds + other.transportSeconds,
                idleSeconds + other.idleSeconds,
                fuelMeasuredSeconds + other.fuelMeasuredSeconds,
                fuelLiters + other.fuelLiters);
    }
}
