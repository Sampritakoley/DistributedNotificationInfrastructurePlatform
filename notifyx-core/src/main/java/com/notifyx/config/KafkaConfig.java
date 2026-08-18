package com.notifyx.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling   // Moved here from OutboxPoller (component) — correct placement
public class KafkaConfig {

    public static final String TOPIC_EMAIL = "notifyx.events.email";
    public static final String TOPIC_SMS   = "notifyx.events.sms";
    public static final String TOPIC_PUSH  = "notifyx.events.push";

    @Bean
    public NewTopic emailTopic() {
        return TopicBuilder.name(TOPIC_EMAIL).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic smsTopic() {
        return TopicBuilder.name(TOPIC_SMS).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic pushTopic() {
        return TopicBuilder.name(TOPIC_PUSH).partitions(3).replicas(1).build();
    }
}
