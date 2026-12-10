package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.OrderRequest;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface ComplianceActivities {
    @ActivityMethod
    void createComplianceReview(OrderRequest order);

    @ActivityMethod
    void markComplianceTimedOut(String orderId);
}
