package com.applyproof.applicationservice.health.implementation;

import com.applyproof.applicationservice.health.contract.HealthCheck;
import com.applyproof.applicationservice.health.io.HealthCheckResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DatabaseHealthCheck implements HealthCheck {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseHealthCheck(
            JdbcTemplate jdbcTemplate
    ){
        this.jdbcTemplate = jdbcTemplate;
    }


    @Override
    public String getComponentName() {
        return "mysql";
    }

    @Override
    public HealthCheckResult checkHealth() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);

            return new HealthCheckResult(
                    getComponentName(),
                    "UP",
                    "MySQL database connection is healthy"
            );
        } catch (Exception exception) {
            return new HealthCheckResult(
                    getComponentName(),
                    "DOWN",
                    "MySQL database connection failed"
            );
        }
    }
}
