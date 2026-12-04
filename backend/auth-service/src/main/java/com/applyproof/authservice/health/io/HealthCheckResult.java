package com.applyproof.authservice.health.io;

public record HealthCheckResult(
        String component,
        String status,
        String message
) {
}
