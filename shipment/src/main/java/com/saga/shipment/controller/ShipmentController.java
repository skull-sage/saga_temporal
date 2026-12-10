package com.saga.shipment.controller;

import com.saga.shipment.application.ShipmentService;
import com.saga.shipment.domain.Shipment;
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
@RequestMapping("/shipments")
public class ShipmentController {

    private final ShipmentService shipmentService;

    public ShipmentController(ShipmentService shipmentService) {
        this.shipmentService = shipmentService;
    }

    public record ScheduleRequest(
        String orderId,
        String itemId,
        String customerId,
        String shippingAddress,
        boolean simulateFailure
    ) {
    }

    public record CancelRequest(String orderId) {
    }

    @PostMapping("/schedule")
    public ResponseEntity<Shipment> scheduleShipping(@RequestBody ScheduleRequest request) {
        return ResponseEntity.ok(
            shipmentService.scheduleShipping(
                request.orderId(),
                request.itemId(),
                request.customerId(),
                request.shippingAddress(),
                request.simulateFailure()
            )
        );
    }

    @PostMapping("/cancel")
    public ResponseEntity<Map<String, Object>> cancelShipping(@RequestBody CancelRequest request) {
        Shipment shipment = shipmentService.cancelShipping(request.orderId());
        if (shipment == null) {
            return ResponseEntity.ok(Map.of("orderId", request.orderId(), "status", "NO_SHIPMENT_FOUND"));
        }
        return ResponseEntity.ok(Map.of(
            "orderId", shipment.getOrderId(),
            "status", shipment.getStatus()
        ));
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> getState() {
        return ResponseEntity.ok(shipmentService.getState());
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, String>> handleBusinessError(RuntimeException ex) {
        return ResponseEntity.status(HttpStatusCode.valueOf(422))
            .body(Map.of("error", ex.getMessage()));
    }
}
