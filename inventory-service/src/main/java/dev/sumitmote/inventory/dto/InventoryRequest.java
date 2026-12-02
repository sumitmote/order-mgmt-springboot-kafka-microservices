package dev.sumitmote.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record InventoryRequest(
        @NotNull Long productId,
        @NotBlank String productName,
        @NotNull @PositiveOrZero Integer quantity) {
}
