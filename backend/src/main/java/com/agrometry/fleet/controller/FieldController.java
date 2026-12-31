package com.agrometry.fleet.controller;

import com.agrometry.common.security.CanManageFleet;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.FieldResponse;
import com.agrometry.fleet.dto.CreateFieldRequest;
import com.agrometry.fleet.dto.UpdateFieldRequest;
import com.agrometry.fleet.service.FieldService;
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
@RequestMapping("/api/fields")
public class FieldController {

    private final FieldService fieldService;

    public FieldController(FieldService fieldService) {
        this.fieldService = fieldService;
    }

    @GetMapping
    PageResponse<FieldResponse> list(
            @RequestParam(required = false) UUID establishmentId,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return fieldService.list(establishmentId, includeInactive, page, size);
    }

    @GetMapping("/{id}")
    FieldResponse get(@PathVariable UUID id) {
        return fieldService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @CanManageFleet
    FieldResponse create(@Valid @RequestBody CreateFieldRequest request) {
        return fieldService.create(request);
    }

    @PutMapping("/{id}")
    @CanManageFleet
    FieldResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateFieldRequest request) {
        return fieldService.update(id, request);
    }
}
