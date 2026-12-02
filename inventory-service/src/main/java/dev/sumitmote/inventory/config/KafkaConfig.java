package dev.sumitmote.inventory.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJsonMessageConverter;

@Configuration
public class KafkaConfig {

    public static final String PRODUCT_CREATED_TOPIC = "product.created";
    public static final String ORDER_PLACED_TOPIC = "order.placed";
    public static final String INVENTORY_RESULT_TOPIC = "inventory.result";
    public static final String ORDER_CANCELLED_TOPIC = "order.cancelled";

    @Bean
    public NewTopic inventoryResultTopic() {
        return TopicBuilder.name(INVENTORY_RESULT_TOPIC).partitions(3).replicas(1).build();
    }

    /**
     * Converts the JSON string of each record into the type of the @KafkaListener method parameter.
     */
    @Bean
    public RecordMessageConverter jsonMessageConverter() {
        return new StringJsonMessageConverter();
    }
}
