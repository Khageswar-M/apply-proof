package com.applyproof.authservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic kafkaMailTopic(){
//        return TopicBuilder.name("mail-topic")
        return TopicBuilder.name("mail-event")
                .partitions(2)
                .replicas(1)
                .build();
    }
}
