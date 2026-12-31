package com.agrometry.alerts.controller;

import com.agrometry.alerts.dto.AlertRuleResponse;
import com.agrometry.alerts.dto.UpdateAlertRuleRequest;
import com.agrometry.alerts.model.AlertType;
import com.agrometry.alerts.service.AlertRuleService;
import com.agrometry.common.security.CanManageFleet;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alert-rules")
public class AlertRuleController {

    private final AlertRuleService ruleService;

    public AlertRuleController(AlertRuleService ruleService) {
        this.ruleService = ruleService;
    }

    @GetMapping
    List<AlertRuleResponse> list(@RequestParam(required = false) UUID machineId) {
        return ruleService.list(machineId);
    }

    @PutMapping("/{type}")
    @CanManageFleet
    AlertRuleResponse update(
            @PathVariable AlertType type,
            @RequestParam(required = false) UUID machineId,
            @Valid @RequestBody UpdateAlertRuleRequest request) {
        return ruleService.update(type, machineId, request);
    }

    @DeleteMapping("/{type}")
    @CanManageFleet
    AlertRuleResponse reset(@PathVariable AlertType type, @RequestParam(required = false) UUID machineId) {
        return ruleService.reset(type, machineId);
    }
}
