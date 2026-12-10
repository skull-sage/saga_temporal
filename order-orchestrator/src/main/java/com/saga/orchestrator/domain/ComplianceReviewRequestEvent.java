package com.saga.orchestrator.domain;

import java.math.BigDecimal;

public record ComplianceReviewRequestEvent(
    String orderId,
    String workflowId,
    String customerId,
    BigDecimal amount,
    String originCountry,
    String documentRefs
) {
}
