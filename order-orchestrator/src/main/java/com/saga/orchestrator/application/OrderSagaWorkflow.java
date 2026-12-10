package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.OrderRequest;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface OrderSagaWorkflow {
    @WorkflowMethod
    String processOrder(OrderRequest order);
}
