package dev.sumitmote.order.event;

import java.util.List;

/**
 * Consumed from topic "inventory.result". status is RESERVED or REJECTED.
 */
public record InventoryResultEvent(String orderId, String status, String reason, List<StockLine> lines) {

    public static final String RESERVED_STATUS = "RESERVED";

    public record StockLine(Long productId, String productName, int ordered, int remaining) {
    }
}
