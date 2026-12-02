package dev.sumitmote.inventory.event;

/**
 * Consumed from topic "product.created".
 */
public record ProductCreatedEvent(Long productId, String name, int initialStock) {
}
