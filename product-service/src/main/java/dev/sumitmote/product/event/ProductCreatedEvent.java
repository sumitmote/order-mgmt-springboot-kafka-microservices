package dev.sumitmote.product.event;

/**
 * Published to topic "product.created" so the inventory service can create a stock record.
 */
public record ProductCreatedEvent(Long productId, String name, int initialStock) {
}
