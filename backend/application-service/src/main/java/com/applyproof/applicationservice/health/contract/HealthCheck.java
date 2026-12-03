package com.applyproof.applicationservice.health.contract;

import com.applyproof.applicationservice.health.io.HealthCheckResult;

public interface HealthCheck {
    String getComponentName();

    HealthCheckResult checkHealth();
}

