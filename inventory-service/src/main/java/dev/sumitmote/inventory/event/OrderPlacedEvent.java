package dev.sumitmote.inventory.event;

import java.math.BigDecimal;
import java.util.List;

/**
 * Consumed from topic "order.placed".
 */
public record OrderPlacedEvent(String orderId, String customerName, List<Line> items, BigDecimal totalAmount) {

    public record Line(Long productId, String productName, int quantity, BigDecimal price) {
    }
}
