package com.saga.inventory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    @Id
    private String itemId;
    private String name;
    private int availableQuantity;
    private int reservedQuantity;

    protected InventoryItem() {
    }

    public InventoryItem(String itemId, String name, int availableQuantity, int reservedQuantity) {
        this.itemId = itemId;
        this.name = name;
        this.availableQuantity = availableQuantity;
        this.reservedQuantity = reservedQuantity;
    }

    public void reserve(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        if (this.availableQuantity < quantity) {
            throw new IllegalStateException(
                "Insufficient inventory for item=" + itemId + ", available=" + availableQuantity + ", requested=" + quantity
            );
        }
        this.availableQuantity -= quantity;
        this.reservedQuantity += quantity;
    }

    public void release(int quantity) {
        int releasable = Math.min(this.reservedQuantity, quantity);
        this.reservedQuantity -= releasable;
        this.availableQuantity += releasable;
    }

    public String getItemId() {
        return itemId;
    }

    public String getName() {
        return name;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }
}
