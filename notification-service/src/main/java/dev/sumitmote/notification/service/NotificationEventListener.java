package dev.sumitmote.notification.service;

import dev.sumitmote.notification.entity.Notification;
import dev.sumitmote.notification.event.InventoryResultEvent;
import dev.sumitmote.notification.event.OrderPlacedEvent;
import dev.sumitmote.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationRepository repository;

    public NotificationEventListener(NotificationRepository repository) {
        this.repository = repository;
    }

    @KafkaListener(topics = "order.placed")
    public void onOrderPlaced(@Payload OrderPlacedEvent event) {
        log.info("Received order.placed: {}", event);
        repository.save(new Notification("ORDER_PLACED", event.orderId(),
                "Order " + event.orderId() + " placed successfully (total " + event.totalAmount() + ")"));
    }

    @KafkaListener(topics = "inventory.result")
    public void onInventoryResult(@Payload InventoryResultEvent event) {
        log.info("Received inventory.result: {}", event);
        if ("RESERVED".equals(event.status())) {
            event.lines().forEach(l -> repository.save(new Notification("STOCK_UPDATED", event.orderId(),
                    "Order " + event.orderId() + ": " + l.productName() + " stock reduced by " + l.ordered()
                            + ", " + l.remaining() + " left")));
        } else {
            repository.save(new Notification("ORDER_REJECTED", event.orderId(),
                    "Order " + event.orderId() + " rejected: " + event.reason()));
        }
    }
}
