package com.applyproof.applicationservice.controller;

import com.applyproof.applicationservice.health.contract.HealthCheck;
import com.applyproof.applicationservice.health.io.HealthCheckResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/applications/health")
public class HealthCheckController {

    private final List<HealthCheck> healthChecks;

    public HealthCheckController(List<HealthCheck> healthChecks) {
        this.healthChecks = healthChecks;
    }

    // Check all components
    @GetMapping
    public ResponseEntity<Map<String, Object>> checkAllHealth() {

        Map<String, HealthCheckResult> results = healthChecks.stream()
                .map(HealthCheck::checkHealth)
                .collect(Collectors.toMap(
                        HealthCheckResult::component,
                        Function.identity()
                ));

        boolean allHealthy = results.values().stream()
                .allMatch(result -> "UP".equals(result.status()));

        Map<String, Object> response = Map.of(
                "status", allHealthy ? "UP" : "DOWN",
                "components", results
        );

        return ResponseEntity
                .status(allHealthy ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
                .body(response);
    }

    // Check an individual component
    @GetMapping("/{component}")
    public ResponseEntity<HealthCheckResult> checkComponent(
            @PathVariable String component
    ) {

        return healthChecks.stream()
                .filter(check -> check.getComponentName().equalsIgnoreCase(component))
                .findFirst()
                .map(HealthCheck::checkHealth)
                .map(result -> ResponseEntity
                        .status("UP".equals(result.status())
                                ? HttpStatus.OK
                                : HttpStatus.SERVICE_UNAVAILABLE)
                        .body(result))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
