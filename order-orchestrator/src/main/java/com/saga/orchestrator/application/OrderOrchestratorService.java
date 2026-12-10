package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.ComplianceDecision;
import com.saga.orchestrator.domain.OrderRequest;
import com.saga.orchestrator.domain.OrderSaga;
import com.saga.orchestrator.infrastructure.DownstreamClients;
import com.saga.orchestrator.infrastructure.OrderSagaRepository;
import io.temporal.api.common.v1.WorkflowExecution;
import io.temporal.api.workflowservice.v1.DescribeWorkflowExecutionRequest;
import io.temporal.api.workflowservice.v1.DescribeWorkflowExecutionResponse;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class OrderOrchestratorService {

    private static final String TASK_QUEUE = "order-saga-queue";

    private final WorkflowClient workflowClient;
    private final OrderSagaRepository orderSagaRepository;
    private final DownstreamClients downstreamClients;

    public OrderOrchestratorService(
        WorkflowClient workflowClient,
        OrderSagaRepository orderSagaRepository,
        DownstreamClients downstreamClients
    ) {
        this.workflowClient = workflowClient;
        this.orderSagaRepository = orderSagaRepository;
        this.downstreamClients = downstreamClients;
    }

    public Map<String, Object> startOrderSaga(OrderRequest input) {
        OrderRequest order = normalizeOrder(input);
        String workflowId = "order-saga-" + order.orderId();
        orderSagaRepository.save(new OrderSaga(order, workflowId));

        OrderSagaWorkflow workflow = workflowClient.newWorkflowStub(
            OrderSagaWorkflow.class,
            WorkflowOptions.newBuilder()
                .setTaskQueue(TASK_QUEUE)
                .setWorkflowId(workflowId)
                .build()
        );

        WorkflowClient.start(workflow::processOrder, order);

        return Map.of(
            "orderId", order.orderId(),
            "workflowId", workflowId,
            "status", "PROCESSING"
        );
    }

    public Map<String, Object> startComplianceOrderSaga(OrderRequest input) {
        OrderRequest order = normalizeOrder(input);
        String workflowId = "compliance-order-saga-" + order.orderId();
        orderSagaRepository.save(new OrderSaga(order, workflowId));

        ComplianceOrderSagaWorkflow workflow = workflowClient.newWorkflowStub(
            ComplianceOrderSagaWorkflow.class,
            WorkflowOptions.newBuilder()
                .setTaskQueue(TASK_QUEUE)
                .setWorkflowId(workflowId)
                .build()
        );

        WorkflowClient.start(workflow::processOrderWithCompliance, order);

        return Map.of(
            "orderId", order.orderId(),
            "workflowId", workflowId,
            "status", "PENDING_COMPLIANCE"
        );
    }

    public void submitComplianceDecision(String workflowId, ComplianceDecision decision) {
        ComplianceOrderSagaWorkflow workflow =
            workflowClient.newWorkflowStub(ComplianceOrderSagaWorkflow.class, workflowId);
        workflow.submitComplianceDecision(decision);
    }

    public Map<String, Object> getComplianceStage(String workflowId) {
        ComplianceOrderSagaWorkflow workflow =
            workflowClient.newWorkflowStub(ComplianceOrderSagaWorkflow.class, workflowId);
        return Map.of(
            "workflowId", workflowId,
            "stage", workflow.getComplianceStage()
        );
    }

    public Map<String, Object> getWorkflowStatus(String workflowId) {
        DescribeWorkflowExecutionResponse response = workflowClient.getWorkflowServiceStubs()
            .blockingStub()
            .describeWorkflowExecution(
                DescribeWorkflowExecutionRequest.newBuilder()
                    .setNamespace(workflowClient.getOptions().getNamespace())
                    .setExecution(WorkflowExecution.newBuilder().setWorkflowId(workflowId).build())
                    .build()
            );

        var info = response.getWorkflowExecutionInfo();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("workflowId", workflowId);
        result.put("runId", info.getExecution().getRunId());
        result.put("temporalStatus", info.getStatus().name());
        result.put("historyLength", info.getHistoryLength());
        orderSagaRepository.findByWorkflowId(workflowId).ifPresent(order -> result.put("order", order));
        return result;
    }

    public Map<String, Object> getAggregatedState() {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("orders", orderSagaRepository.findAll());
        state.put("compliance", downstreamClients.getComplianceState());
        state.put("inventory", downstreamClients.getInventoryState());
        state.put("payment", downstreamClients.getPaymentState());
        state.put("shipment", downstreamClients.getShipmentState());
        return state;
    }

    private OrderRequest normalizeOrder(OrderRequest input) {
        String orderId = (input.orderId() == null || input.orderId().isBlank())
            ? "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()
            : input.orderId();

        return new OrderRequest(
            orderId,
            input.itemId(),
            input.customerId(),
            input.quantity(),
            input.amount(),
            input.shippingAddress(),
            input.simulateShipmentFailure(),
            input.originCountry(),
            input.documentRefs()
        );
    }
}
