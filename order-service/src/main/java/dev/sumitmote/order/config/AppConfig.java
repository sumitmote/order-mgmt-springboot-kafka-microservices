package dev.sumitmote.order.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJsonMessageConverter;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.web.client.RestClient;

@Configuration
public class AppConfig {

    public static final String ORDER_PLACED_TOPIC = "order.placed";
    public static final String INVENTORY_RESULT_TOPIC = "inventory.result";
    public static final String ORDER_CANCELLED_TOPIC = "order.cancelled";

    // Inventory consumes placed orders to reserve stock.
    @Bean
    public NewTopic orderPlacedTopic() {
        return TopicBuilder.name(ORDER_PLACED_TOPIC).partitions(3).replicas(1).build();
    }

    // Inventory restores reserved quantities when this event is consumed.
    @Bean
    public NewTopic orderCancelledTopic() {
        return TopicBuilder.name(ORDER_CANCELLED_TOPIC).partitions(3).replicas(1).build();
    }

    // Maps JSON Kafka payloads to each listener's declared event record.
    @Bean
    public RecordMessageConverter jsonMessageConverter() {
        return new StringJsonMessageConverter();
    }

    @Bean
    public RestClient productServiceClient(@LoadBalanced RestClient.Builder builder,
                                           @Value("${product-service.url}") String baseUrl) {
        return builder.baseUrl(baseUrl).build();
    }

    /** Builder whose requests resolve service names (e.g. http://PRODUCT-SERVICE) through Eureka. */
    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }
}
