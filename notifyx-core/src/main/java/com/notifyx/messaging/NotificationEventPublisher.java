package com.notifyx.messaging;

import com.notifyx.config.KafkaConfig;
import com.notifyx.domain.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventPublisher {

    private final KafkaTemplate<String, Notification> kafkaTemplate;

    /**
     * Publishes a notification event to the appropriate Kafka topic.
     * Uses the notification ID as the partition key to guarantee ordering
     * for all events of the same notification (retries, DLQ replays).
     */
    public void publish(Notification notification) {
        String topic = getTopicForChannel(notification.getChannel().name());
        String key = notification.getId().toString();

        kafkaTemplate.send(topic, key, notification)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish notification {} to topic {}: {}",
                                key, topic, ex.getMessage());
                    } else {
                        log.debug("Published notification {} to topic {} partition {}",
                                key, topic, result.getRecordMetadata().partition());
                    }
                });
    }

    private String getTopicForChannel(String channel) {
        return switch (channel) {
            case "EMAIL" -> KafkaConfig.TOPIC_EMAIL;
            case "SMS"   -> KafkaConfig.TOPIC_SMS;
            case "PUSH"  -> KafkaConfig.TOPIC_PUSH;
            default -> throw new IllegalArgumentException("Unsupported channel: " + channel);
        };
    }
}
