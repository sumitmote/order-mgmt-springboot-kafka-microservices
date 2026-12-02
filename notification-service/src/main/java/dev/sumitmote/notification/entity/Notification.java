package dev.sumitmote.notification.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String type;
    private String orderId;
    private String message;
    private String recipientEmail;
    private String recipientMobile;
    private String channels;
    @jakarta.persistence.Column(name = "is_read")
    private boolean read;
    private Instant createdAt;

    protected Notification() {
    }

    public Notification(String type, String orderId, String message) {
        this(type, orderId, message, null, null, "IN_APP");
    }

    public Notification(String type, String orderId, String message, String recipientEmail, String recipientMobile, String channels) {
        this.type = type;
        this.orderId = orderId;
        this.message = message;
        this.recipientEmail = recipientEmail;
        this.recipientMobile = recipientMobile;
        this.channels = channels;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getMessage() {
        return message;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public String getRecipientMobile() {
        return recipientMobile;
    }

    public String getChannels() {
        return channels;
    }

    public boolean isRead() {
        return read;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
