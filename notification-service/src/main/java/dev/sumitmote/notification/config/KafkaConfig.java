package dev.sumitmote.notification.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJsonMessageConverter;

@Configuration
public class KafkaConfig {

    @Bean
    public RecordMessageConverter jsonMessageConverter() {
        // Convert each JSON message to the event record type expected by its listener.
        return new StringJsonMessageConverter();
    }
}
