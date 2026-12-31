package com.agrometry.telemetry.controller;

import com.agrometry.common.web.PageResponse;
import com.agrometry.telemetry.dto.FleetOverviewResponse;
import com.agrometry.telemetry.dto.MachineStatusResponse;
import com.agrometry.telemetry.dto.TelemetryEventResponse;
import com.agrometry.telemetry.dto.TelemetrySeriesResponse;
import com.agrometry.telemetry.dto.TrackPointResponse;
import com.agrometry.telemetry.service.TelemetryQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TelemetryController {

    private final TelemetryQueryService queryService;

    public TelemetryController(TelemetryQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/machines/{id}/telemetry")
    PageResponse<TelemetryEventResponse> history(
            @PathVariable UUID id,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "100") @Min(1) @Max(1000) int size) {
        return queryService.history(id, from, to, page, size);
    }

    @GetMapping("/machines/{id}/track")
    List<TrackPointResponse> track(
            @PathVariable UUID id, @RequestParam Instant from, @RequestParam Instant to) {
        return queryService.track(id, from, to);
    }

    @GetMapping("/machines/{id}/telemetry/series")
    TelemetrySeriesResponse series(
            @PathVariable UUID id, @RequestParam Instant from, @RequestParam Instant to) {
        return queryService.series(id, from, to);
    }

    @GetMapping("/machines/{id}/status")
    MachineStatusResponse status(@PathVariable UUID id) {
        return queryService.status(id);
    }

    @GetMapping("/fleet/overview")
    FleetOverviewResponse overview() {
        return queryService.overview();
    }
}
