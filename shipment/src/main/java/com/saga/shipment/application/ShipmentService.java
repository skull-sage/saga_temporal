package com.saga.shipment.application;

import com.saga.shipment.domain.Shipment;
import com.saga.shipment.domain.ShipmentStatus;
import com.saga.shipment.infrastructure.ShipmentRepository;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShipmentService {

    private final ShipmentRepository shipmentRepository;

    public ShipmentService(ShipmentRepository shipmentRepository) {
        this.shipmentRepository = shipmentRepository;
    }

    @Transactional
    public Shipment scheduleShipping(
        String orderId,
        String itemId,
        String customerId,
        String shippingAddress,
        boolean simulateFailure
    ) {
        var existing = shipmentRepository.findById(orderId);
        if (existing.isPresent()) {
            return existing.get();
        }

        if (simulateFailure || shippingAddress == null || shippingAddress.isBlank()
            || shippingAddress.toUpperCase().contains("INVALID")) {
            throw new IllegalStateException(
                "Shipping validation failed for order=" + orderId + ", address=" + shippingAddress
            );
        }

        Shipment shipment = new Shipment(orderId, itemId, customerId, shippingAddress, ShipmentStatus.SCHEDULED);
        return shipmentRepository.save(shipment);
    }

    @Transactional
    public Shipment cancelShipping(String orderId) {
        var existingOpt = shipmentRepository.findById(orderId);
        if (existingOpt.isEmpty()) {
            return null;
        }
        Shipment shipment = existingOpt.get();
        if (shipment.getStatus() == ShipmentStatus.CANCELLED) {
            return shipment;
        }
        shipment.cancel();
        return shipmentRepository.save(shipment);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getState() {
        return Map.of("shipments", shipmentRepository.findAll());
    }
}
