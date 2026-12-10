package com.saga.compliance.controller;

import com.saga.compliance.application.ComplianceService;
import com.saga.compliance.domain.ComplianceReview;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/compliance")
public class ComplianceController {

    private final ComplianceService complianceService;

    public ComplianceController(ComplianceService complianceService) {
        this.complianceService = complianceService;
    }

    public record DecisionRequest(boolean approved, String reviewerId, String notes) {
    }

    @PostMapping("/reviews/{orderId}/decision")
    public ResponseEntity<ComplianceReview> submitDecision(
        @PathVariable String orderId,
        @RequestBody DecisionRequest request
    ) {
        return ResponseEntity.ok(
            complianceService.submitDecision(orderId, request.approved(), request.reviewerId(), request.notes())
        );
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> getState() {
        return ResponseEntity.ok(complianceService.getState());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }
}
