package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.ComplianceDecision;
import com.saga.orchestrator.domain.OrderRequest;
import io.temporal.workflow.QueryMethod;
import io.temporal.workflow.SignalMethod;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface ComplianceOrderSagaWorkflow {
    @WorkflowMethod
    String processOrderWithCompliance(OrderRequest order);

    @SignalMethod
    void submitComplianceDecision(ComplianceDecision decision);

    @QueryMethod
    String getComplianceStage();
}
