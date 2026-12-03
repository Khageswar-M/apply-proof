package com.applyproof.authservice.health.contract;

import com.applyproof.authservice.health.io.HealthCheckResult;

public interface HealthCheck {
    String getComponentName();

    HealthCheckResult checkHealth();
}

