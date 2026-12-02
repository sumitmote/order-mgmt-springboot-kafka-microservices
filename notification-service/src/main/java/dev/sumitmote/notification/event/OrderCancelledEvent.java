package dev.sumitmote.notification.event;

import java.math.BigDecimal;
import java.util.List;

public record OrderCancelledEvent(
        String orderId,
        String customerName,
        List<Line> items,
        BigDecimal totalAmount,
        String reason) {

    public record Line(Long productId, String productName, int quantity, BigDecimal price) {
    }
}
