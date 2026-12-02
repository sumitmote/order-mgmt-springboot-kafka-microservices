package dev.sumitmote.inventory.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Remembers which orders were already applied so a redelivered Kafka message
 * (at-least-once delivery) does not reduce stock twice.
 */
@Entity
@Table(name = "processed_orders")
public class ProcessedOrder {

    @Id
    private String orderId;

    protected ProcessedOrder() {
    }

    public ProcessedOrder(String orderId) {
        this.orderId = orderId;
    }

    public String getOrderId() {
        return orderId;
    }
}
