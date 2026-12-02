package dev.sumitmote.order.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import dev.sumitmote.order.config.AppConfig;
import dev.sumitmote.order.dto.OrderRequest;
import dev.sumitmote.order.dto.ProductResponse;
import dev.sumitmote.order.entity.CustomerOrder;
import dev.sumitmote.order.entity.OrderLine;
import dev.sumitmote.order.event.InventoryResultEvent;
import dev.sumitmote.order.event.OrderPlacedEvent;
import dev.sumitmote.order.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository repository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final RestClient productServiceClient;

    public OrderService(OrderRepository repository, KafkaTemplate<String, Object> kafkaTemplate, RestClient productServiceClient) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.productServiceClient = productServiceClient;
    }

    public List<CustomerOrder> findAll() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    public CustomerOrder findById(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order " + id + " not found"));
    }

    public CustomerOrder place(OrderRequest request) {
        List<OrderLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (OrderRequest.Item item : request.items()) {
            ProductResponse product = fetchProduct(item.productId());
            lines.add(new OrderLine(product.id(), product.name(), product.price(), item.quantity()));
            total = total.add(product.price().multiply(BigDecimal.valueOf(item.quantity())));
        }

        String orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CustomerOrder order = repository.save(new CustomerOrder(orderId, request.customerName(), total, lines));

        OrderPlacedEvent event = new OrderPlacedEvent(
                order.getId(),
                order.getCustomerName(),
                lines.stream().map(l -> new OrderPlacedEvent.Line(l.getProductId(), l.getProductName(), l.getQuantity(), l.getPrice())).toList(),
                total);
        try {
            kafkaTemplate.send(AppConfig.ORDER_PLACED_TOPIC, order.getId(), event).get(10, TimeUnit.SECONDS);
            log.info("Published order.placed: {}", event);
        } catch (Exception e) {
            order.updateStatus(CustomerOrder.FAILED, "Could not publish order event");
            repository.save(order);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Order saved but event could not be published", e);
        }
        return order;
    }

    public void applyInventoryResult(InventoryResultEvent result) {
        repository.findById(result.orderId()).ifPresentOrElse(order -> {
            if (InventoryResultEvent.RESERVED_STATUS.equals(result.status())) {
                order.updateStatus(CustomerOrder.CONFIRMED, null);
            } else {
                order.updateStatus(CustomerOrder.REJECTED, result.reason());
            }
            repository.save(order);
            log.info("Order {} is now {}", order.getId(), order.getStatus());
        }, () -> log.warn("Received inventory.result for unknown order {}", result.orderId()));
    }

    private ProductResponse fetchProduct(Long productId) {
        try {
            ProductResponse product = productServiceClient.get()
                    .uri("/api/products/{id}", productId)
                    .retrieve()
                    .body(ProductResponse.class);
            if (product == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product " + productId + " not found");
            }
            return product;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product " + productId + " not found");
        } catch (ResourceAccessException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "product-service is not reachable", e);
        }
    }
}
