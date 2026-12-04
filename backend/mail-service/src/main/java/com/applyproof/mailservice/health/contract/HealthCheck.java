package com.applyproof.mailservice.health.contract;

import com.applyproof.mailservice.health.io.HealthCheckResult;

public interface HealthCheck {
    String getComponentName();

    HealthCheckResult checkHealth();
}

