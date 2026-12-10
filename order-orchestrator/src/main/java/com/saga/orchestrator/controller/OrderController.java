package com.saga.orchestrator.controller;

import com.saga.orchestrator.application.OrderOrchestratorService;
import com.saga.orchestrator.domain.OrderRequest;
import io.grpc.StatusRuntimeException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderController {

    private final OrderOrchestratorService orchestratorService;

    public OrderController(OrderOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
    }

    @PostMapping("/place-order/regular")
    public ResponseEntity<Map<String, Object>> placeRegularOrder(@RequestBody OrderRequest request) {
        return ResponseEntity.accepted().body(orchestratorService.startOrderSaga(request));
    }

    @PostMapping("/place-order/compliance")
    public ResponseEntity<Map<String, Object>> placeComplianceOrder(@RequestBody OrderRequest request) {
        return ResponseEntity.accepted().body(orchestratorService.startComplianceOrderSaga(request));
    }

    @GetMapping("/orders/workflows/{workflowId}")
    public ResponseEntity<Map<String, Object>> getWorkflowStatus(@PathVariable String workflowId) {
        return ResponseEntity.ok(orchestratorService.getWorkflowStatus(workflowId));
    }

    @GetMapping("/orders/workflows/{workflowId}/compliance-stage")
    public ResponseEntity<Map<String, Object>> getComplianceStage(@PathVariable String workflowId) {
        return ResponseEntity.ok(orchestratorService.getComplianceStage(workflowId));
    }

    @GetMapping("/orders/state")
    public ResponseEntity<Map<String, Object>> getAggregatedState() {
        return ResponseEntity.ok(orchestratorService.getAggregatedState());
    }

    @ExceptionHandler(StatusRuntimeException.class)
    public ResponseEntity<Map<String, String>> handleGrpcNotFound(StatusRuntimeException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(Map.of("error", ex.getStatus().getDescription() != null ? ex.getStatus().getDescription() : ex.getMessage()));
    }
}
