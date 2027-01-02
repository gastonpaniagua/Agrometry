package com.agrometry.analytics.dto;

import com.agrometry.analytics.model.EngineUsage;
import com.agrometry.analytics.model.MachineUsage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/** Las fechas son días locales y ambas están incluidas. */
public record UsageReportResponse(
        LocalDate from, LocalDate to, EngineUsageResponse totals, List<MachineUsageResponse> machines) {

    public static UsageReportResponse from(LocalDate from, LocalDate to, List<MachineUsage> machines) {
        EngineUsage totals = machines.stream().map(MachineUsage::total).reduce(EngineUsage.NONE, EngineUsage::plus);
        return new UsageReportResponse(
                from, to, EngineUsageResponse.from(totals), machines.stream().map(MachineUsageResponse::from).toList());
    }

    static BigDecimal rounded(Double value) {
        return value == null ? null : BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
