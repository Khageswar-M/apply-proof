package com.applyproof.authservice.health.implementation;

import com.applyproof.authservice.health.contract.HealthCheck;
import com.applyproof.authservice.health.io.HealthCheckResult;
import org.springframework.stereotype.Component;

@Component
public class AuthHealthCheck implements HealthCheck {
    @Override
    public String getComponentName() {
        return "auth";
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
