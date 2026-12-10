package com.saga.orchestrator.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "orders")
public class OrderSaga {

    @Id
    private String orderId;
    private String workflowId;
    private String itemId;
    private String customerId;
    private int quantity;
    private BigDecimal amount;
    private String shippingAddress;

    @Enumerated(EnumType.STRING)
    private OrderSagaStatus status;

    private String failureReason;
    private Instant createdAt;
    private Instant updatedAt;

    protected OrderSaga() {
    }

    public OrderSaga(OrderRequest request, String workflowId) {
        this.orderId = request.orderId();
        this.workflowId = workflowId;
        this.itemId = request.itemId();
        this.customerId = request.customerId();
        this.quantity = request.quantity();
        this.amount = request.amount();
        this.shippingAddress = request.shippingAddress();
        this.status = OrderSagaStatus.PROCESSING;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void markPendingCompliance() {
        this.status = OrderSagaStatus.PENDING_COMPLIANCE;
        this.updatedAt = Instant.now();
    }

    public void markCompleted() {
        this.status = OrderSagaStatus.COMPLETED;
        this.failureReason = null;
        this.updatedAt = Instant.now();
    }

    public void markCompensated(String reason) {
        this.status = OrderSagaStatus.COMPENSATED;
        this.failureReason = reason;
        this.updatedAt = Instant.now();
    }

    public String getOrderId() {
        return orderId;
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public String getItemId() {
        return itemId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public OrderSagaStatus getStatus() {
        return status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
