package dev.sumitmote.inventory.event;

import java.util.List;

/**
 * Published to topic "inventory.result" after an order was checked against stock.
 * status is RESERVED (stock reduced) or REJECTED (not enough stock).
 */
public record InventoryResultEvent(String orderId, String status, String reason, List<StockLine> lines) {

    public static final String RESERVED = "RESERVED";
    public static final String REJECTED = "REJECTED";

    public record StockLine(Long productId, String productName, int ordered, int remaining) {
    }
}
