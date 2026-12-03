package com.applyproof.applicationservice.health.implementation;

import com.applyproof.applicationservice.health.contract.HealthCheck;
import com.applyproof.applicationservice.health.io.HealthCheckResult;
import org.springframework.stereotype.Component;

@Component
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
