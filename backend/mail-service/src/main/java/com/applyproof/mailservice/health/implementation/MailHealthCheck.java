package com.applyproof.mailservice.health.implementation;

import com.applyproof.mailservice.health.contract.HealthCheck;
import com.applyproof.mailservice.health.io.HealthCheckResult;
import org.springframework.stereotype.Component;

@Component
public class MailHealthCheck implements HealthCheck {
    @Override
    public String getComponentName() {
        return "mail";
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
