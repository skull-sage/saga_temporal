package com.saga.inventory.application;

import com.saga.inventory.domain.InventoryItem;
import com.saga.inventory.domain.InventoryReservation;
import com.saga.inventory.domain.ReservationStatus;
import com.saga.inventory.infrastructure.InventoryItemRepository;
import com.saga.inventory.infrastructure.InventoryReservationRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final InventoryItemRepository itemRepository;
    private final InventoryReservationRepository reservationRepository;

    public InventoryService(
        InventoryItemRepository itemRepository,
        InventoryReservationRepository reservationRepository
    ) {
        this.itemRepository = itemRepository;
        this.reservationRepository = reservationRepository;
    }

    @Transactional
    public InventoryReservation reserveInventory(String orderId, String itemId, int quantity) {
        // Idempotent check by orderId
        var existing = reservationRepository.findById(orderId);
        if (existing.isPresent()) {
            return existing.get();
        }

        InventoryItem item = itemRepository.findByIdForUpdate(itemId)
            .orElseThrow(() -> new IllegalArgumentException("Item not found: " + itemId));

        item.reserve(quantity);
        itemRepository.save(item);

        InventoryReservation reservation = new InventoryReservation(
            orderId, itemId, quantity, ReservationStatus.RESERVED
        );
        return reservationRepository.save(reservation);
    }

    @Transactional
    public InventoryReservation releaseInventory(String orderId) {
        var existingOpt = reservationRepository.findById(orderId);
        if (existingOpt.isEmpty()) {
            // Safe no-op if forward step never persisted a reservation
            return null;
        }
        InventoryReservation reservation = existingOpt.get();
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            return reservation;
        }

        InventoryItem item = itemRepository.findByIdForUpdate(reservation.getItemId())
            .orElseThrow(() -> new IllegalArgumentException("Item not found: " + reservation.getItemId()));

        item.release(reservation.getQuantity());
        itemRepository.save(item);

        reservation.markReleased();
        return reservationRepository.save(reservation);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getState() {
        List<InventoryItem> items = itemRepository.findAll();
        List<InventoryReservation> reservations = reservationRepository.findAll();
        return Map.of(
            "items", items,
            "reservations", reservations
        );
    }
}
