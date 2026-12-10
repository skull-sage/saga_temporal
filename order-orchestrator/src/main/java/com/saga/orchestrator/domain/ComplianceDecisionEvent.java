package com.saga.orchestrator.domain;

public record ComplianceDecisionEvent(
    String orderId,
    String workflowId,
    boolean approved,
    String reviewerId,
    String notes
) {
}
