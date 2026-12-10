package com.saga.payment.controller;

import com.saga.payment.application.PaymentService;
import com.saga.payment.domain.PaymentTransaction;
import java.math.BigDecimal;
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
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    public record ChargeRequest(String orderId, String customerId, BigDecimal amount) {
    }

    public record RefundRequest(String orderId) {
    }

    @PostMapping("/charge")
    public ResponseEntity<PaymentTransaction> chargePayment(@RequestBody ChargeRequest request) {
        return ResponseEntity.ok(
            paymentService.chargePayment(request.orderId(), request.customerId(), request.amount())
        );
    }

    @PostMapping("/refund")
    public ResponseEntity<Map<String, Object>> refundPayment(@RequestBody RefundRequest request) {
        PaymentTransaction tx = paymentService.refundPayment(request.orderId());
        if (tx == null) {
            return ResponseEntity.ok(Map.of("orderId", request.orderId(), "status", "NO_TRANSACTION_FOUND"));
        }
        return ResponseEntity.ok(Map.of(
            "orderId", tx.getOrderId(),
            "customerId", tx.getCustomerId(),
            "amount", tx.getAmount(),
            "status", tx.getStatus()
        ));
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> getState() {
        return ResponseEntity.ok(paymentService.getState());
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, String>> handleBusinessError(RuntimeException ex) {
        return ResponseEntity.status(HttpStatusCode.valueOf(422))
            .body(Map.of("error", ex.getMessage()));
    }
}
