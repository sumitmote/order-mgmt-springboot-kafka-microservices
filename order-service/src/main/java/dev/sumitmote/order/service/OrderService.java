package dev.sumitmote.order.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import dev.sumitmote.order.config.AppConfig;
import dev.sumitmote.order.dto.OrderRequest;
import dev.sumitmote.order.dto.ProductResponse;
import dev.sumitmote.order.dto.UserProfileRequest;
import dev.sumitmote.order.entity.CustomerOrder;
import dev.sumitmote.order.entity.CustomerWallet;
import dev.sumitmote.order.entity.OrderLine;
import dev.sumitmote.order.entity.UserProfile;
import dev.sumitmote.order.event.InventoryResultEvent;
import dev.sumitmote.order.event.OrderCancelledEvent;
import dev.sumitmote.order.event.OrderPlacedEvent;
import dev.sumitmote.order.repository.CustomerWalletRepository;
import dev.sumitmote.order.repository.OrderRepository;
import dev.sumitmote.order.repository.UserProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final BigDecimal INITIAL_WALLET_BALANCE = new BigDecimal("2000.00");

    private final OrderRepository repository;
    private final CustomerWalletRepository walletRepository;
    private final UserProfileRepository userProfileRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final RestClient productServiceClient;

    public OrderService(OrderRepository repository,
                        CustomerWalletRepository walletRepository,
                        UserProfileRepository userProfileRepository,
                        KafkaTemplate<String, Object> kafkaTemplate,
                        RestClient.Builder productServiceClientBuilder,
                        @Value("${product-service.url:http://product-service}") String productServiceUrl) {
        this.repository = repository;
        this.walletRepository = walletRepository;
        this.userProfileRepository = userProfileRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.productServiceClient = productServiceClientBuilder.baseUrl(productServiceUrl).build();
    }

    public List<CustomerOrder> findAll() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    public CustomerOrder findById(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order " + id + " not found"));
    }

    public CustomerWallet getWallet(String customerName) {
        return getOrCreateWallet(customerName);
    }

    public UserProfile getProfile(String customerName) {
        return userProfileRepository.findById(customerName)
                .orElseGet(() -> {
                    String defaultEmail = customerName.toLowerCase().replaceAll("\\s+", "") + "@example.com";
                    String defaultMobile = "+91 9876543210";
                    String defaultAddress = "42 Tech Innovation Street, Pune, MH, India";
                    UserProfile created = new UserProfile(customerName, defaultEmail, defaultMobile, defaultAddress, "");
                    return userProfileRepository.save(created);
                });
    }

    @Transactional
    public UserProfile updateProfile(String customerName, UserProfileRequest request) {
        // Retrieve existing profile or create default one for customer
        UserProfile profile = getProfile(customerName);
        if (request == null) {
            return profile;
        }
        if (request.email() != null) {
            profile.setEmail(request.email());
        }
        if (request.mobile() != null) {
            profile.setMobile(request.mobile());
        }
        if (request.address() != null) {
            profile.setAddress(request.address());
        }
        if (request.profilePicture() != null) {
            profile.setProfilePicture(request.profilePicture());
        }
        return userProfileRepository.save(profile);
    }

    @Transactional
    public CustomerOrder place(OrderRequest request) {
        // Validate request and collect all items for the order
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order must contain at least one item");
        }
        List<OrderLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (OrderRequest.Item item : request.items()) {
            ProductResponse product = fetchProduct(item.productId());
            if (product == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product " + item.productId() + " not found");
            }
            lines.add(new OrderLine(product.id(), product.name(), product.price(), item.quantity()));
            total = total.add(product.price().multiply(BigDecimal.valueOf(item.quantity())));
        }

        // Retrieve or create wallet and check sufficient balance
        CustomerWallet wallet = getOrCreateWallet(request.customerName());
        if (wallet == null || wallet.getBalance().compareTo(total) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Insufficient wallet balance. Available: $" + (wallet != null ? wallet.getBalance() : "0") + ", Required: $" + total);
        }

        // Deduct amount from customer wallet
        wallet.setBalance(wallet.getBalance().subtract(total));
        walletRepository.save(wallet);

        String orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CustomerOrder order = repository.save(new CustomerOrder(orderId, request.customerName(), total, lines));

        OrderPlacedEvent event = new OrderPlacedEvent(
                order.getId(),
                order.getCustomerName(),
                lines.stream().map(l -> new OrderPlacedEvent.Line(l.getProductId(), l.getProductName(), l.getQuantity(), l.getPrice())).toList(),
                total);
        try {
            // Use orderId as the key to keep an order's event sequence on one partition.
            kafkaTemplate.send(AppConfig.ORDER_PLACED_TOPIC, order.getId(), event).get(10, TimeUnit.SECONDS);
            log.info("Published order.placed: {}", event);
        } catch (Exception e) {
            // Revert wallet deduction
            wallet.setBalance(wallet.getBalance().add(total));
            walletRepository.save(wallet);

            order.updateStatus(CustomerOrder.FAILED, "Could not publish order event");
            repository.save(order);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Order saved but event could not be published", e);
        }
        return order;
    }

    @Transactional
    public CustomerOrder cancel(String orderId) {
        // Validate order exists and can be cancelled
        if (orderId == null || orderId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order ID cannot be empty");
        }
        CustomerOrder order = findById(orderId);
        if (order == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        if (CustomerOrder.CANCELLED.equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order " + orderId + " is already cancelled");
        }
        if (CustomerOrder.REJECTED.equals(order.getStatus()) || CustomerOrder.FAILED.equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot cancel order with status " + order.getStatus());
        }

        order.updateStatus(CustomerOrder.CANCELLED, "Cancelled by user");
        repository.save(order);

        // Refund amount back to customer wallet
        CustomerWallet wallet = getOrCreateWallet(order.getCustomerName());
        if (wallet != null) {
            wallet.setBalance(wallet.getBalance().add(order.getTotalAmount()));
        }
        walletRepository.save(wallet);
        log.info("Refunded ${} to wallet for customer {}. New balance: ${}",
                order.getTotalAmount(), order.getCustomerName(), wallet.getBalance());

        OrderCancelledEvent event = new OrderCancelledEvent(
                order.getId(),
                order.getCustomerName(),
                order.getItems().stream().map(l -> new OrderCancelledEvent.Line(l.getProductId(), l.getProductName(), l.getQuantity(), l.getPrice())).toList(),
                order.getTotalAmount(),
                "Cancelled by user");

        try {
            // Inventory and notifications consume this event to release stock and inform the user.
            kafkaTemplate.send(AppConfig.ORDER_CANCELLED_TOPIC, order.getId(), event).get(10, TimeUnit.SECONDS);
            log.info("Published order.cancelled: {}", event);
        } catch (Exception e) {
            log.error("Failed to publish order.cancelled event for order {}", order.getId(), e);
        }
        return order;
    }

    @Transactional
    public void applyInventoryResult(InventoryResultEvent result) {
        // Handle inventory result and update order status
        if (result == null) {
            log.warn("Received null inventory result event");
            return;
        }
        repository.findById(result.orderId()).ifPresentOrElse(order -> {
            if (InventoryResultEvent.RESERVED_STATUS.equals(result.status())) {
                order.updateStatus(CustomerOrder.CONFIRMED, null);
            } else {
                order.updateStatus(CustomerOrder.REJECTED, result.reason());
                // Refund full amount to customer wallet when inventory reservation fails
                CustomerWallet wallet = getOrCreateWallet(order.getCustomerName());
                if (wallet != null) {
                    wallet.setBalance(wallet.getBalance().add(order.getTotalAmount()));
                    walletRepository.save(wallet);
                }
                log.info("Refunded ${} to wallet for customer {} due to inventory rejection",
                        order.getTotalAmount(), order.getCustomerName());
            }
            repository.save(order);
            log.info("Order {} is now {}", order.getId(), order.getStatus());
        }, () -> log.warn("Received inventory.result for unknown order {}", result.orderId()));
    }

    private CustomerWallet getOrCreateWallet(String customerName) {
        return walletRepository.findById(customerName)
                .orElseGet(() -> walletRepository.save(new CustomerWallet(customerName, INITIAL_WALLET_BALANCE)));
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
