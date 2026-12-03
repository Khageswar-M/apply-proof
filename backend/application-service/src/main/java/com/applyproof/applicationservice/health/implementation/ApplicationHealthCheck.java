package com.applyproof.applicationservice.health.implementation;

import com.applyproof.applicationservice.health.contract.HealthCheck;
import com.applyproof.applicationservice.health.io.HealthCheckResult;

public class ApplicationHealthCheck implements HealthCheck {
    @Override
    public String getComponentName() {
        return "";
    }

    @Override
    public HealthCheckResult checkHealth() {
        return null;
    }
}
