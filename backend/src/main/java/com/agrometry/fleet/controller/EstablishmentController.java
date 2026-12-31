package com.agrometry.fleet.controller;

import com.agrometry.common.security.CanManageFleet;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.EstablishmentResponse;
import com.agrometry.fleet.dto.CreateEstablishmentRequest;
import com.agrometry.fleet.dto.UpdateEstablishmentRequest;
import com.agrometry.fleet.service.EstablishmentService;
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
@RequestMapping("/api/establishments")
public class EstablishmentController {

    private final EstablishmentService establishmentService;

    public EstablishmentController(EstablishmentService establishmentService) {
        this.establishmentService = establishmentService;
    }

    @GetMapping
    PageResponse<EstablishmentResponse> list(
            @RequestParam(required = false) UUID clientId,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return establishmentService.list(clientId, includeInactive, page, size);
    }

    @GetMapping("/{id}")
    EstablishmentResponse get(@PathVariable UUID id) {
        return establishmentService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @CanManageFleet
    EstablishmentResponse create(@Valid @RequestBody CreateEstablishmentRequest request) {
        return establishmentService.create(request);
    }

    @PutMapping("/{id}")
    @CanManageFleet
    EstablishmentResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateEstablishmentRequest request) {
        return establishmentService.update(id, request);
    }
}
