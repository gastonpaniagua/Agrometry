package com.agrometry.analytics.service;

import com.agrometry.analytics.dto.UsageReportResponse;
import com.agrometry.analytics.repository.UsageQueryRepository;
import com.agrometry.common.error.InvalidRequestException;
import com.agrometry.common.security.CurrentUser;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final int MAX_DAYS = 31;

    private final UsageQueryRepository usageRepository;
    private final CurrentUser currentUser;

    public AnalyticsService(UsageQueryRepository usageRepository, CurrentUser currentUser) {
        this.usageRepository = usageRepository;
        this.currentUser = currentUser;
    }

    public UsageReportResponse usage(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new InvalidRequestException("La fecha inicial no puede ser posterior a la final");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
            throw new InvalidRequestException("El período no puede superar los " + MAX_DAYS + " días");
        }
        return UsageReportResponse.from(from, to, usageRepository.findUsage(currentUser.organizationId(), from, to));
    }
}
