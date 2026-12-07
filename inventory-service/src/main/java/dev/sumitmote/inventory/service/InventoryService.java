package dev.sumitmote.inventory.service;

import java.util.ArrayList;
import java.util.List;

import dev.sumitmote.inventory.dto.InventoryRequest;
import dev.sumitmote.inventory.dto.QuantityRequest;
import dev.sumitmote.inventory.entity.InventoryItem;
import dev.sumitmote.inventory.entity.ProcessedOrder;
import dev.sumitmote.inventory.event.InventoryResultEvent;
import dev.sumitmote.inventory.event.OrderCancelledEvent;
import dev.sumitmote.inventory.event.OrderPlacedEvent;
import dev.sumitmote.inventory.event.ProductCreatedEvent;
import dev.sumitmote.inventory.repository.InventoryRepository;
import dev.sumitmote.inventory.repository.ProcessedOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventoryRepository;
    private final ProcessedOrderRepository processedOrderRepository;

    public InventoryService(InventoryRepository inventoryRepository, ProcessedOrderRepository processedOrderRepository) {
        this.inventoryRepository = inventoryRepository;
        this.processedOrderRepository = processedOrderRepository;
    }

    public List<InventoryItem> findAll() {
        return inventoryRepository.findAll();
    }

    public InventoryItem findByProductId(Long productId) {
        return inventoryRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No inventory for product " + productId));
    }

    @Transactional
    public InventoryItem create(InventoryRequest request) {
        // Create new inventory item with validation for duplicate products
        if (request == null || request.productId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product ID is required");
        }
        if (inventoryRepository.existsById(request.productId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Inventory for product " + request.productId() + " already exists");
        }
        InventoryItem item = new InventoryItem(request.productId(), request.productName(), request.quantity());
        InventoryItem saved = inventoryRepository.save(item);
        log.info("Created inventory item for product {} ({}) with stock {}", saved.getProductId(), saved.getProductName(), saved.getQuantity());
        return saved;
    }

    @Transactional
    public InventoryItem update(Long productId, QuantityRequest request) {
        // Update inventory quantity and product name fields if provided
        if (productId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product ID is required");
        }
        InventoryItem item = findByProductId(productId);
        if (request != null) {
            if (request.quantity() != null) {
                item.setQuantity(request.quantity());
            }
            if (request.productName() != null && !request.productName().isBlank()) {
                item.setProductName(request.productName());
            }
        }
        return inventoryRepository.save(item);
    }

    @Transactional
    public void delete(Long productId) {
        InventoryItem item = findByProductId(productId);
        inventoryRepository.delete(item);
        log.info("Deleted inventory item for product {}", productId);
    }

    @Transactional
    public void createFor(ProductCreatedEvent event) {
        if (inventoryRepository.existsById(event.productId())) {
            log.info("Inventory for product {} already exists, ignoring duplicate event", event.productId());
            return;
        }
        inventoryRepository.save(new InventoryItem(event.productId(), event.name(), event.initialStock()));
        log.info("Created inventory for product {} ({}) with stock {}", event.productId(), event.name(), event.initialStock());
    }

    /**
     * Reduces stock for every line of the order, or reduces nothing and rejects the whole order.
     * Returns null when the order was already processed (duplicate delivery).
     */
    @Transactional
    public InventoryResultEvent reserve(OrderPlacedEvent order) {
        // Validate order and check for idempotency
        if (order == null) {
            log.warn("Received null order for inventory reservation");
            return new InventoryResultEvent("", InventoryResultEvent.REJECTED, "Invalid order", List.of());
        }
        if (processedOrderRepository.existsById(order.orderId())) {
            log.info("Order {} already processed, skipping", order.orderId());
            return null;
        }
        processedOrderRepository.save(new ProcessedOrder(order.orderId()));

        // Check all items have sufficient stock before deducting
        if (order.items() == null || order.items().isEmpty()) {
            log.warn("Order {} has no items", order.orderId());
            return new InventoryResultEvent(order.orderId(), InventoryResultEvent.REJECTED, "Order has no items", List.of());
        }
        for (OrderPlacedEvent.Line line : order.items()) {
            InventoryItem item = inventoryRepository.findById(line.productId()).orElse(null);
            if (item == null || item.getQuantity() < line.quantity()) {
                int available = item == null ? 0 : item.getQuantity();
                String reason = "Insufficient stock for " + line.productName() + " (requested " + line.quantity() + ", available " + available + ")";
                log.warn("Order {} rejected: {}", order.orderId(), reason);
                return new InventoryResultEvent(order.orderId(), InventoryResultEvent.REJECTED, reason, List.of());
            }
        }

        List<InventoryResultEvent.StockLine> lines = new ArrayList<>();
        for (OrderPlacedEvent.Line line : order.items()) {
            InventoryItem item = inventoryRepository.findById(line.productId()).orElseThrow();
            item.setQuantity(item.getQuantity() - line.quantity());
            lines.add(new InventoryResultEvent.StockLine(item.getProductId(), item.getProductName(), line.quantity(), item.getQuantity()));
            log.info("Order {}: product {} stock reduced by {}, remaining {}", order.orderId(), item.getProductId(), line.quantity(), item.getQuantity());
        }
        return new InventoryResultEvent(order.orderId(), InventoryResultEvent.RESERVED, null, lines);
    }

    /**
     * Reverts stock for each item in the cancelled order.
     */
    @Transactional
    public void releaseStock(OrderCancelledEvent event) {
        // Restore inventory quantities for cancelled order items
        if (event == null) {
            log.warn("Received null order cancelled event");
            return;
        }
        if (event.items() == null) {
            log.info("No items to release for order {}", event.orderId());
            return;
        }
        for (OrderCancelledEvent.Line line : event.items()) {
            if (line == null) {
                log.warn("Skipping null line item");
                continue;
            }
            inventoryRepository.findById(line.productId()).ifPresentOrElse(item -> {
                item.setQuantity(item.getQuantity() + line.quantity());
                inventoryRepository.save(item);
                log.info("Order {}: reverted stock for product {} by {}, new quantity {}",
                        event.orderId(), line.productId(), line.quantity(), item.getQuantity());
            }, () -> log.warn("Cannot revert stock for product {}: inventory item not found", line.productId()));
        }
    }
}
