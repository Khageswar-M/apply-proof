package com.applyproof.analyticservice.health.contract;


import com.applyproof.analyticservice.health.io.HealthCheckResult;

public interface HealthCheck {
    String getComponentName();

    HealthCheckResult checkHealth();
}

