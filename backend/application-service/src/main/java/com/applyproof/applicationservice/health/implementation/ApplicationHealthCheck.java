package com.applyproof.applicationservice.health.implementation;

import com.applyproof.applicationservice.health.contract.HealthCheck;
import com.applyproof.applicationservice.health.io.HealthCheckResult;

public class ApplicationHealthCheck implements HealthCheck {
    @Override
    public String getComponentName() {
        return "application";
    }

    @Override
    public HealthCheckResult checkHealth() {
        return new HealthCheckResult(
                getComponentName(),
                "UP",
                "Application is running"
        );
    }
}
