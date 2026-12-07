package dev.sumitmote.inventory.controller;

import java.util.List;

import dev.sumitmote.inventory.dto.InventoryRequest;
import dev.sumitmote.inventory.dto.QuantityRequest;
import dev.sumitmote.inventory.entity.InventoryItem;
import dev.sumitmote.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<InventoryItem> list() {
        return service.findAll();
    }

    @GetMapping("/{productId}")
    public InventoryItem get(@PathVariable Long productId) {
        // Retrieve inventory item for product
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("Product ID must be a positive number");
        }
        return service.findByProductId(productId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryItem create(@Valid @RequestBody InventoryRequest request) {
        // Create new inventory entry for product
        if (request == null) {
            throw new IllegalArgumentException("Inventory request is required");
        }
        return service.create(request);
    }

    @PutMapping("/{productId}")
    public InventoryItem update(@PathVariable Long productId, @Valid @RequestBody QuantityRequest request) {
        // Update inventory quantity for product
        if (productId == null || productId <= 0 || request == null) {
            throw new IllegalArgumentException("Product ID and request are required");
        }
        return service.update(productId, request);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long productId) {
        // Delete inventory item for product
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("Product ID must be a positive number");
        }
        service.delete(productId);
    }
}
