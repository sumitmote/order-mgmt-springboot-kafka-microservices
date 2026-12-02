package dev.sumitmote.order.event;

import java.math.BigDecimal;
import java.util.List;

/**
 * Published to topic "order.cancelled". Consumed by inventory-service and notification-service.
 */
public record OrderCancelledEvent(
        String orderId,
        String customerName,
        List<Line> items,
        BigDecimal totalAmount,
        String reason) {

    public record Line(Long productId, String productName, int quantity, BigDecimal price) {
    }
}
