package com.agrometry.fleet.controller;

import com.agrometry.common.security.CanManageFleet;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.CreateDeviceRequest;
import com.agrometry.fleet.dto.DeviceResponse;
import com.agrometry.fleet.dto.UpdateDeviceRequest;
import com.agrometry.fleet.service.DeviceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @GetMapping
    PageResponse<DeviceResponse> list(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return deviceService.list(includeInactive, page, size);
    }

    @GetMapping("/{id}")
    DeviceResponse get(@PathVariable UUID id) {
        return deviceService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @CanManageFleet
    DeviceResponse create(@Valid @RequestBody CreateDeviceRequest request) {
        return deviceService.create(request);
    }

    @PutMapping("/{id}")
    @CanManageFleet
    DeviceResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateDeviceRequest request) {
        return deviceService.update(id, request);
    }
}
