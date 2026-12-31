package com.agrometry.fleet.controller;

import com.agrometry.common.security.CanManageFleet;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.CreateOperatorRequest;
import com.agrometry.fleet.dto.OperatorResponse;
import com.agrometry.fleet.dto.UpdateOperatorRequest;
import com.agrometry.fleet.service.OperatorService;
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
@RequestMapping("/api/operators")
public class OperatorController {

    private final OperatorService operatorService;

    public OperatorController(OperatorService operatorService) {
        this.operatorService = operatorService;
    }

    @GetMapping
    PageResponse<OperatorResponse> list(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return operatorService.list(includeInactive, page, size);
    }

    @GetMapping("/{id}")
    OperatorResponse get(@PathVariable UUID id) {
        return operatorService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @CanManageFleet
    OperatorResponse create(@Valid @RequestBody CreateOperatorRequest request) {
        return operatorService.create(request);
    }

    @PutMapping("/{id}")
    @CanManageFleet
    OperatorResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateOperatorRequest request) {
        return operatorService.update(id, request);
    }
}
