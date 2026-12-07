package dev.sumitmote.inventory.service;

import java.util.concurrent.TimeUnit;

import dev.sumitmote.inventory.config.KafkaConfig;
import dev.sumitmote.inventory.event.InventoryResultEvent;
import dev.sumitmote.inventory.event.OrderCancelledEvent;
import dev.sumitmote.inventory.event.OrderPlacedEvent;
import dev.sumitmote.inventory.event.ProductCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventListener.class);

    private final InventoryService inventoryService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public InventoryEventListener(InventoryService inventoryService, KafkaTemplate<String, Object> kafkaTemplate) {
        this.inventoryService = inventoryService;
        this.kafkaTemplate = kafkaTemplate;
    }

    // Create stock when product-service announces a new product.
    @KafkaListener(topics = KafkaConfig.PRODUCT_CREATED_TOPIC)
    public void onProductCreated(@Payload ProductCreatedEvent event) {
        // Create inventory entry when new product is created
        if (event == null) {
            log.warn("Received null product created event");
            return;
        }
        log.info("Received product.created: {}", event);
        inventoryService.createFor(event);
    }

    // Reserve stock, then publish the result for order-service.
    @KafkaListener(topics = KafkaConfig.ORDER_PLACED_TOPIC)
    public void onOrderPlaced(@Payload OrderPlacedEvent order) throws Exception {
        // Reserve stock for order and publish inventory result
        if (order == null) {
            log.warn("Received null order placed event");
            return;
        }
        log.info("Received order.placed: {}", order);
        InventoryResultEvent result = inventoryService.reserve(order);
        if (result != null) {
            // Key the response by orderId so results for the same order remain ordered.
            kafkaTemplate.send(KafkaConfig.INVENTORY_RESULT_TOPIC, order.orderId(), result).get(10, TimeUnit.SECONDS);
            log.info("Published inventory.result: {}", result);
        }
    }

    // Restore stock for an order cancelled by order-service.
    @KafkaListener(topics = KafkaConfig.ORDER_CANCELLED_TOPIC)
    public void onOrderCancelled(@Payload OrderCancelledEvent event) {
        // Revert reserved stock back to inventory for cancelled orders
        if (event == null) {
            log.warn("Received null order cancelled event");
            return;
        }
        log.info("Received order.cancelled: {}", event);
        inventoryService.releaseStock(event);
    }
}
