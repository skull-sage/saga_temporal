package com.saga.orchestrator.domain;

public record ComplianceDecision(
    boolean approved,
    String reviewerId,
    String notes
) {
}
