package com.applyproof.applicationservice.health.implementation;

import com.applyproof.applicationservice.health.contract.HealthCheck;
import com.applyproof.applicationservice.health.io.HealthCheckResult;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisHealthCheck implements HealthCheck {

    private final StringRedisTemplate redisTemplate;

    public RedisHealthCheck(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public String getComponentName() {
        return "redis";
    }

    @Override
    public HealthCheckResult checkHealth() {
        try {
            String response = redisTemplate.getConnectionFactory()
                    .getConnection()
                    .ping();

            if ("PONG".equalsIgnoreCase(response)) {
                return new HealthCheckResult(
                        getComponentName(),
                        "UP",
                        "Redis connection is healthy"
                );
            }

            return new HealthCheckResult(
                    getComponentName(),
                    "DOWN",
                    "Redis did not return PONG"
            );

        } catch (Exception exception) {
            return new HealthCheckResult(
                    getComponentName(),
                    "DOWN",
                    "Redis connection failed"
            );
        }
    }
}
