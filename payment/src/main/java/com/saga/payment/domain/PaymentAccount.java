package com.saga.payment.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "payment_accounts")
public class PaymentAccount {

    @Id
    private String customerId;
    private String customerName;
    private BigDecimal balance;

    protected PaymentAccount() {
    }

    public PaymentAccount(String customerId, String customerName, BigDecimal balance) {
        this.customerId = customerId;
        this.customerName = customerName;
        this.balance = balance;
    }

    public void charge(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Charge amount must be positive");
        }
        if (this.balance.compareTo(amount) < 0) {
            throw new IllegalStateException(
                "Insufficient balance for customer=" + customerId + ", balance=" + balance + ", requested=" + amount
            );
        }
        this.balance = this.balance.subtract(amount);
    }

    public void refund(BigDecimal amount) {
        this.balance = this.balance.add(amount);
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public BigDecimal getBalance() {
        return balance;
    }
}
