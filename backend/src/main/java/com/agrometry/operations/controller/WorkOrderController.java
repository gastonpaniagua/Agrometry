package com.agrometry.operations.controller;

import com.agrometry.common.security.CanManageFleet;
import com.agrometry.common.security.CanOperateWorkOrders;
import com.agrometry.common.web.PageResponse;
import com.agrometry.operations.dto.WorkOrderRequest;
import com.agrometry.operations.dto.WorkOrderResponse;
import com.agrometry.operations.model.WorkOrderStatus;
import com.agrometry.operations.service.WorkOrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Set;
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
@RequestMapping("/api/work-orders")
public class WorkOrderController {

    private final WorkOrderService orderService;

    public WorkOrderController(WorkOrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    PageResponse<WorkOrderResponse> list(
            @RequestParam(required = false) Set<WorkOrderStatus> status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orderService.list(status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @CanManageFleet
    WorkOrderResponse create(@Valid @RequestBody WorkOrderRequest request) {
        return orderService.create(request);
    }

    @PutMapping("/{id}")
    @CanManageFleet
    WorkOrderResponse update(@PathVariable UUID id, @Valid @RequestBody WorkOrderRequest request) {
        return orderService.update(id, request);
    }

    @PostMapping("/{id}/start")
    @CanOperateWorkOrders
    WorkOrderResponse start(@PathVariable UUID id) {
        return orderService.start(id);
    }

    @PostMapping("/{id}/pause")
    @CanOperateWorkOrders
    WorkOrderResponse pause(@PathVariable UUID id) {
        return orderService.pause(id);
    }

    @PostMapping("/{id}/finish")
    @CanOperateWorkOrders
    WorkOrderResponse finish(@PathVariable UUID id) {
        return orderService.finish(id);
    }

    @PostMapping("/{id}/cancel")
    @CanManageFleet
    WorkOrderResponse cancel(@PathVariable UUID id) {
        return orderService.cancel(id);
    }
}
