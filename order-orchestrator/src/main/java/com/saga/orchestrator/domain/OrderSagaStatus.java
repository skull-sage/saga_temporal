package com.saga.orchestrator.domain;

public enum OrderSagaStatus {
    PROCESSING,
    PENDING_COMPLIANCE,
    COMPLETED,
    COMPENSATED
}
