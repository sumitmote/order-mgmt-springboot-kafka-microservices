package dev.sumitmote.notification.event;

import java.util.List;

public record InventoryResultEvent(String orderId, String status, String reason, List<StockLine> lines) {

    public record StockLine(Long productId, String productName, int ordered, int remaining) {
    }
}
