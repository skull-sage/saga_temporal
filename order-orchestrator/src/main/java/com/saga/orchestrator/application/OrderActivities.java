package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.OrderRequest;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface OrderActivities {
    @ActivityMethod
    void reserveInventory(OrderRequest order);

    @ActivityMethod
    void releaseInventory(OrderRequest order);

    @ActivityMethod
    void chargePayment(OrderRequest order);

    @ActivityMethod
    void refundPayment(OrderRequest order);

    @ActivityMethod
    void scheduleShipping(OrderRequest order);

    @ActivityMethod
    void cancelShipping(OrderRequest order);

    @ActivityMethod
    void markOrderCompleted(String orderId);

    @ActivityMethod
    void markOrderCompensated(String orderId, String reason);
}
