package dev.sumitmote.inventory.dto;

import jakarta.validation.constraints.PositiveOrZero;

public record QuantityRequest(
        @PositiveOrZero Integer quantity,
        String productName) {
}
