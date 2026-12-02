package dev.sumitmote.order.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "customer_wallets")
public class CustomerWallet {

    @Id
    private String customerName;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal balance;

    protected CustomerWallet() {
    }

    public CustomerWallet(String customerName, BigDecimal balance) {
        this.customerName = customerName;
        this.balance = balance;
    }

    public String getCustomerName() {
        return customerName;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }
}
