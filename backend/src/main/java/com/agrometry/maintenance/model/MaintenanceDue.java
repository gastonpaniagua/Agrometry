package com.agrometry.maintenance.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Situación de un plan. Los datos del criterio que no usa van en null.
 *
 * @param dueBy el criterio más avanzado, que es el que define el estado
 * @param progressPct porcentaje usado del intervalo; supera 100 si está vencido
 * @param remainingHours negativas si se pasó
 * @param remainingDays negativos si se pasó
 */
public record MaintenanceDue(
        MaintenanceStatus status,
        MaintenanceCriterion dueBy,
        BigDecimal progressPct,
        BigDecimal elapsedHours,
        BigDecimal remainingHours,
        LocalDate dueDate,
        Long remainingDays) {

    private static final BigDecimal UPCOMING_PCT = BigDecimal.valueOf(85);
    private static final BigDecimal OVERDUE_PCT = BigDecimal.valueOf(100);

    static MaintenanceDue calculate(MaintenancePlanState plan, LocalDate today) {
        BigDecimal elapsedHours = null;
        BigDecimal remainingHours = null;
        LocalDate dueDate = null;
        Long remainingDays = null;
        MaintenanceCriterion dueBy = null;
        BigDecimal progress = null;

        if (plan.intervalHours() != null) {
            BigDecimal interval = BigDecimal.valueOf(plan.intervalHours());
            elapsedHours = plan.currentHours().subtract(plan.lastServiceHours()).max(BigDecimal.ZERO);
            remainingHours = interval.subtract(elapsedHours);
            progress = percentage(elapsedHours, interval);
            dueBy = MaintenanceCriterion.HORAS;
        }
        if (plan.intervalDays() != null) {
            dueDate = plan.lastServiceDate().plusDays(plan.intervalDays());
            remainingDays = ChronoUnit.DAYS.between(today, dueDate);
            BigDecimal elapsedDays = BigDecimal.valueOf(plan.intervalDays() - remainingDays).max(BigDecimal.ZERO);
            BigDecimal daysProgress = percentage(elapsedDays, BigDecimal.valueOf(plan.intervalDays()));
            if (progress == null || daysProgress.compareTo(progress) > 0) {
                progress = daysProgress;
                dueBy = MaintenanceCriterion.DIAS;
            }
        }
        return new MaintenanceDue(
                statusOf(progress), dueBy, progress, elapsedHours, remainingHours, dueDate, remainingDays);
    }

    private static MaintenanceStatus statusOf(BigDecimal progress) {
        if (progress.compareTo(OVERDUE_PCT) >= 0) {
            return MaintenanceStatus.VENCIDO;
        }
        return progress.compareTo(UPCOMING_PCT) >= 0 ? MaintenanceStatus.PROXIMO : MaintenanceStatus.AL_DIA;
    }

    /** Redondea hacia abajo para no dar por vencido un plan al que todavía le falta algo. */
    private static BigDecimal percentage(BigDecimal elapsed, BigDecimal interval) {
        return elapsed.multiply(OVERDUE_PCT).divide(interval, 1, RoundingMode.DOWN);
    }
}
