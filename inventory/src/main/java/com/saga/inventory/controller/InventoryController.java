package com.saga.inventory.controller;

import com.saga.inventory.application.InventoryService;
import com.saga.inventory.domain.InventoryReservation;
import java.util.Map;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    public record ReserveRequest(String orderId, String itemId, int quantity) {
    }

    public record ReleaseRequest(String orderId) {
    }

    @PostMapping("/reserve")
    public ResponseEntity<InventoryReservation> reserveInventory(@RequestBody ReserveRequest request) {
        InventoryReservation reservation = inventoryService.reserveInventory(
            request.orderId(), request.itemId(), request.quantity()
        );
        return ResponseEntity.ok(reservation);
    }

    @PostMapping("/release")
    public ResponseEntity<Map<String, Object>> releaseInventory(@RequestBody ReleaseRequest request) {
        InventoryReservation reservation = inventoryService.releaseInventory(request.orderId());
        if (reservation == null) {
            return ResponseEntity.ok(Map.of("orderId", request.orderId(), "status", "NO_RESERVATION_FOUND"));
        }
        return ResponseEntity.ok(Map.of(
            "orderId", reservation.getOrderId(),
            "itemId", reservation.getItemId(),
            "quantity", reservation.getQuantity(),
            "status", reservation.getStatus()
        ));
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> getState() {
        return ResponseEntity.ok(inventoryService.getState());
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, String>> handleBusinessError(RuntimeException ex) {
        return ResponseEntity.status(HttpStatusCode.valueOf(422))
            .body(Map.of("error", ex.getMessage()));
    }
}
