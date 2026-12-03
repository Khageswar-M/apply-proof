package com.applyproof.applicationservice.health.implementation;

import com.applyproof.applicationservice.health.contract.HealthCheck;
import com.applyproof.applicationservice.health.io.HealthCheckResult;
import org.apache.kafka.clients.admin.AdminClient;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class KafkaHealthCheck implements HealthCheck {

    private final KafkaAdmin kafkaAdmin;

    public KafkaHealthCheck(KafkaAdmin kafkaAdmin) {
        this.kafkaAdmin = kafkaAdmin;
    }

    @Override
    public String getComponentName() {
        return "kafka";
    }

    @Override
    public HealthCheckResult checkHealth() {
        try (AdminClient adminClient = AdminClient.create(
                kafkaAdmin.getConfigurationProperties()
        )) {

            var brokers = adminClient
                    .describeCluster()
                    .nodes()
                    .get(5, TimeUnit.SECONDS);

            if (brokers.isEmpty()) {
                return new HealthCheckResult(
                        getComponentName(),
                        "DOWN",
                        "No Kafka brokers are available"
                );
            }

            return new HealthCheckResult(
                    getComponentName(),
                    "UP",
                    "Kafka cluster is reachable"
            );

        } catch (Exception exception) {
            return new HealthCheckResult(
                    getComponentName(),
                    "DOWN",
                    "Kafka connection failed"
            );
        }
    }
}
