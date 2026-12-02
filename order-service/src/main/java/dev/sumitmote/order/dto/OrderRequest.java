package dev.sumitmote.order.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderRequest(
        @NotBlank String customerName,
        @NotEmpty @Valid List<Item> items) {

    public record Item(@NotNull Long productId, @Positive int quantity) {
    }
}
