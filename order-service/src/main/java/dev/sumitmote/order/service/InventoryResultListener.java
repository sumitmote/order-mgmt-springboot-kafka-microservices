package dev.sumitmote.order.service;

import dev.sumitmote.order.config.AppConfig;
import dev.sumitmote.order.event.InventoryResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class InventoryResultListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryResultListener.class);

    private final OrderService orderService;

    public InventoryResultListener(OrderService orderService) {
        this.orderService = orderService;
    }

    // Apply inventory's asynchronous reservation decision to the saved order.
    @KafkaListener(topics = AppConfig.INVENTORY_RESULT_TOPIC)
    public void onInventoryResult(@Payload InventoryResultEvent result) {
        // Apply inventory result to update order status (confirmed or rejected)
        if (result == null) {
            log.warn("Received null inventory result event");
            return;
        }
        log.info("Received inventory.result: {}", result);
        orderService.applyInventoryResult(result);
    }
}
