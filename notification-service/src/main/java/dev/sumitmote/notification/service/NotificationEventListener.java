package dev.sumitmote.notification.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.sumitmote.notification.dto.UserProfileDto;
import dev.sumitmote.notification.entity.Notification;
import dev.sumitmote.notification.event.InventoryResultEvent;
import dev.sumitmote.notification.event.OrderCancelledEvent;
import dev.sumitmote.notification.event.OrderPlacedEvent;
import dev.sumitmote.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationRepository repository;
    private final EmailService emailService;
    private final SmsService smsService;
    private final RestClient restClient;
    private final Map<String, String> orderToCustomer = new ConcurrentHashMap<>();

    public NotificationEventListener(NotificationRepository repository,
                                   EmailService emailService,
                                   SmsService smsService,
                                   @LoadBalanced RestClient.Builder restClientBuilder,
                                   @Value("${order-service.url:http://ORDER-SERVICE}") String orderServiceUrl) {
        this.repository = repository;
        this.emailService = emailService;
        this.smsService = smsService;
        this.restClient = restClientBuilder.baseUrl(orderServiceUrl).build();
    }

    // Notify the customer when an order is first submitted.
    @KafkaListener(topics = "order.placed")
    public void onOrderPlaced(@Payload OrderPlacedEvent event) {
comm        // Send notification when order is placed and store for future reference
        if (event == null) {
            log.warn("Received null order placed event");
            return;
        }
        log.info("Received order.placed: {}", event);
        orderToCustomer.put(event.orderId(), event.customerName());

        // Fetch customer profile for contact details
        UserProfileDto profile = fetchProfile(event.customerName());
        String email = profile != null ? profile.email() : null;
        String mobile = profile != null ? profile.mobile() : null;
        String address = profile != null && profile.address() != null ? profile.address() : "Registered Address";

        emailService.sendEmail(email,
                "Kafka Shop: Order " + event.orderId() + " Placed",
                "Hello " + event.customerName() + ",\n\n"
                        + "Your order " + event.orderId() + " has been placed successfully!\n"
                        + "Total Amount: $" + event.totalAmount() + "\n"
                        + "Delivery Address: " + address + "\n\n"
                        + "Our inventory service is currently reserving your stock.\n\n"
                        + "Thank you for shopping with Kafka Shop!");

        smsService.sendSms(mobile,
                "Kafka Shop: Order " + event.orderId() + " placed! Total: $" + event.totalAmount() + ". Verifying inventory stock.");

        repository.save(new Notification("ORDER_PLACED", event.orderId(),
                "Order " + event.orderId() + " placed successfully (total $" + event.totalAmount() + ")",
                email, mobile, "IN_APP, EMAIL, SMS"));
    }

    // Notify the customer after inventory confirms or rejects the order.
    @KafkaListener(topics = "inventory.result")
    public void onInventoryResult(@Payload InventoryResultEvent event) {
        // Notify customer about inventory reservation result (success or rejection)
        if (event == null) {
            log.warn("Received null inventory result event");
            return;
        }
        log.info("Received inventory.result: {}", event);
        String customerName = orderToCustomer.get(event.orderId());
        UserProfileDto profile = fetchProfile(customerName);
        String email = profile != null ? profile.email() : null;
        String mobile = profile != null ? profile.mobile() : null;

        if ("RESERVED".equals(event.status())) {
            emailService.sendEmail(email,
                    "Kafka Shop: Order " + event.orderId() + " Confirmed",
                    "Hello " + (customerName != null ? customerName : "Customer") + ",\n\n"
                            + "Great news! Stock has been reserved for order " + event.orderId() + ".\n"
                            + "Your order is now CONFIRMED and preparing for dispatch.\n\n"
                            + "Thank you,\nKafka Shop Team");

            smsService.sendSms(mobile,
                    "Kafka Shop: Order " + event.orderId() + " is CONFIRMED! Items reserved and preparing for delivery.");

            event.lines().forEach(l -> repository.save(new Notification("STOCK_UPDATED", event.orderId(),
                    "Order " + event.orderId() + ": " + l.productName() + " stock reduced by " + l.ordered()
                            + ", " + l.remaining() + " left",
                    email, mobile, "IN_APP, EMAIL, SMS")));
        } else {
            emailService.sendEmail(email,
                    "Kafka Shop: Order " + event.orderId() + " Rejected",
                    "Hello " + (customerName != null ? customerName : "Customer") + ",\n\n"
                            + "Unfortunately, order " + event.orderId() + " was rejected due to: " + event.reason() + ".\n"
                            + "Any deducted amount has been refunded to your wallet.\n\n"
                            + "Kafka Shop Team");

            smsService.sendSms(mobile,
                    "Kafka Shop: Order " + event.orderId() + " rejected (" + event.reason() + "). Wallet refunded.");

            repository.save(new Notification("ORDER_REJECTED", event.orderId(),
                    "Order " + event.orderId() + " rejected: " + event.reason() + " (Wallet refunded)",
                    email, mobile, "IN_APP, EMAIL, SMS"));
        }
    }

    // Notify the customer when cancellation and refund are requested.
    @KafkaListener(topics = "order.cancelled")
    public void onOrderCancelled(@Payload OrderCancelledEvent event) {
        // Notify customer about order cancellation and refund
        if (event == null) {
            log.warn("Received null order cancelled event");
            return;
        }
        log.info("Received order.cancelled: {}", event);
        UserProfileDto profile = fetchProfile(event.customerName());
        String email = profile != null ? profile.email() : null;
        String mobile = profile != null ? profile.mobile() : null;

        emailService.sendEmail(email,
                "Kafka Shop: Order " + event.orderId() + " Cancelled",
                "Hello " + event.customerName() + ",\n\n"
                        + "Your order " + event.orderId() + " has been cancelled.\n"
                        + "Reserved stock was reverted and $" + event.totalAmount() + " was refunded to your wallet.\n\n"
                        + "Kafka Shop Team");

        smsService.sendSms(mobile,
                "Kafka Shop: Order " + event.orderId() + " cancelled. $" + event.totalAmount() + " refunded to your wallet.");

        repository.save(new Notification("ORDER_CANCELLED", event.orderId(),
                "Order " + event.orderId() + " was cancelled by " + event.customerName() + ". Stock reverted and $" + event.totalAmount() + " refunded to wallet.",
                email, mobile, "IN_APP, EMAIL, SMS"));
    }

    private UserProfileDto fetchProfile(String customerName) {
        // Fetch customer profile from order-service using REST client
        if (customerName == null || customerName.isBlank()) {
            log.debug("Cannot fetch profile: customer name is empty");
            return null;
        }
        try {
            UserProfileDto profile = restClient.get()
                    .uri("/api/orders/profile/{customerName}", customerName)
                    .retrieve()
                    .body(UserProfileDto.class);
            if (profile == null) {
                log.warn("Received null profile from order-service for customer {}", customerName);
            }
            return profile;
        } catch (Exception e) {
            log.warn("Could not fetch user profile for {}: {}", customerName, e.getMessage());
            return null;
        }
    }
}
