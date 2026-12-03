package com.applyproof.analyticservice.health.implementation;


import com.applyproof.analyticservice.health.contract.HealthCheck;
import com.applyproof.analyticservice.health.io.HealthCheckResult;
import org.springframework.stereotype.Component;

@Component
public class AnalyticsHealthCheck implements HealthCheck {
    @Override
    public String getComponentName() {
        return "analytics";
    }

    @Override
    public HealthCheckResult checkHealth() {
        return new HealthCheckResult(
                getComponentName(),
                "UP",
                "Analytics is running"
        );
    }
}
