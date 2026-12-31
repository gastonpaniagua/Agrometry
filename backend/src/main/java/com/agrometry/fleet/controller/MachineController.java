package com.agrometry.fleet.controller;

import com.agrometry.common.security.CanManageFleet;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.CreateMachineRequest;
import com.agrometry.fleet.dto.MachineResponse;
import com.agrometry.fleet.dto.UpdateMachineRequest;
import com.agrometry.fleet.service.MachineService;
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
@RequestMapping("/api/machines")
public class MachineController {

    private final MachineService machineService;

    public MachineController(MachineService machineService) {
        this.machineService = machineService;
    }

    @GetMapping
    PageResponse<MachineResponse> list(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return machineService.list(includeInactive, page, size);
    }

    @GetMapping("/{id}")
    MachineResponse get(@PathVariable UUID id) {
        return machineService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @CanManageFleet
    MachineResponse create(@Valid @RequestBody CreateMachineRequest request) {
        return machineService.create(request);
    }

    @PutMapping("/{id}")
    @CanManageFleet
    MachineResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateMachineRequest request) {
        return machineService.update(id, request);
    }
}
