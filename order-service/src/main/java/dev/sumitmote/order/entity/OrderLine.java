package dev.sumitmote.order.entity;

import java.math.BigDecimal;

import jakarta.persistence.Embeddable;

@Embeddable
public class OrderLine {

    private Long productId;
    private String productName;
    private BigDecimal price;
    private int quantity;

    protected OrderLine() {
    }

    public OrderLine(Long productId, String productName, BigDecimal price, int quantity) {
        this.productId = productId;
        this.productName = productName;
        this.price = price;
        this.quantity = quantity;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getQuantity() {
        return quantity;
    }
}
