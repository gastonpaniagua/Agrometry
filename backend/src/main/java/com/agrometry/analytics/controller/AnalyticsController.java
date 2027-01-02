package com.agrometry.analytics.controller;

import com.agrometry.analytics.dto.UsageReportResponse;
import com.agrometry.analytics.service.AnalyticsService;
import java.time.LocalDate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/usage")
    UsageReportResponse usage(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return analyticsService.usage(from, to);
    }
}
