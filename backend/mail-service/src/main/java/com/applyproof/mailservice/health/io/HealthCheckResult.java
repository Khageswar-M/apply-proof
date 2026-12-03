package com.applyproof.mailservice.health.io;

public record HealthCheckResult(
        String component,
        String status,
        String message
) {
}
