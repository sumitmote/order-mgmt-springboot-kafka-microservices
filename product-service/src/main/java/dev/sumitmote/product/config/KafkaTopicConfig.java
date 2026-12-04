package dev.sumitmote.product.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    public static final String PRODUCT_CREATED_TOPIC = "product.created";

    // Product creation events initialize matching inventory records.
    @Bean
    public NewTopic productCreatedTopic() {
        // Three partitions allow parallel consumers; one replica suits local development.
        return TopicBuilder.name(PRODUCT_CREATED_TOPIC).partitions(3).replicas(1).build();
    }
}
