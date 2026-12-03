package com.applyproof.analyticservice.health.io;

public record HealthCheckResult(
        String component,
        String status,
        String message
) {
}
