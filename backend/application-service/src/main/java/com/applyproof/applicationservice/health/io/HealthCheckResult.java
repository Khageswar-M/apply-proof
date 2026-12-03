package com.applyproof.applicationservice.health.io;

public record HealthCheckResult(
        String component,
        String status,
        String message
) {
}
