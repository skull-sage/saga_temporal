package com.saga.shipment.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "shipments")
public class Shipment {

    @Id
    private String orderId;
    private String itemId;
    private String customerId;
    private String shippingAddress;

    @Enumerated(EnumType.STRING)
    private ShipmentStatus status;

    private Instant updatedAt;

    protected Shipment() {
    }

    public Shipment(String orderId, String itemId, String customerId, String shippingAddress, ShipmentStatus status) {
        this.orderId = orderId;
        this.itemId = itemId;
        this.customerId = customerId;
        this.shippingAddress = shippingAddress;
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public void cancel() {
        this.status = ShipmentStatus.CANCELLED;
        this.updatedAt = Instant.now();
    }

    public String getOrderId() {
        return orderId;
    }

    public String getItemId() {
        return itemId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public ShipmentStatus getStatus() {
        return status;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
