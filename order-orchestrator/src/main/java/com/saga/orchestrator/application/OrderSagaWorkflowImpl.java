package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.OrderRequest;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.failure.ActivityFailure;
import io.temporal.spring.boot.WorkflowImpl;
import io.temporal.workflow.Saga;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import org.slf4j.Logger;

@WorkflowImpl(taskQueues = "order-saga-queue")
public class OrderSagaWorkflowImpl implements OrderSagaWorkflow {

    private static final Logger log = Workflow.getLogger(OrderSagaWorkflowImpl.class);

    private final OrderActivities activities = Workflow.newActivityStub(
        OrderActivities.class,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(10))
            .setRetryOptions(RetryOptions.newBuilder()
                .setMaximumAttempts(3)
                .setInitialInterval(Duration.ofSeconds(1))
                .build())
            .build()
    );

    @Override
    public String processOrder(OrderRequest order) {
        Saga.Options sagaOptions = new Saga.Options.Builder()
            .setParallelCompensation(false)
            .build();
        Saga saga = new Saga(sagaOptions);

        try {
            log.info("Starting Order Saga for orderId={}", order.orderId());

            // Step 1: Inventory
            saga.addCompensation(activities::releaseInventory, order);
            activities.reserveInventory(order);

            // Step 2: Payment
            saga.addCompensation(activities::refundPayment, order);
            activities.chargePayment(order);

            // Step 3: Shipping
            saga.addCompensation(activities::cancelShipping, order);
            activities.scheduleShipping(order);

            activities.markOrderCompleted(order.orderId());
            log.info("Order Saga completed successfully for orderId={}", order.orderId());
            return "COMPLETED";
        } catch (ActivityFailure e) {
            String reason = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
            log.error("Order Saga failed at step [{}], triggering compensations...", e.getActivityType(), e);
            saga.compensate();
            activities.markOrderCompensated(order.orderId(), reason);
            throw e;
        }
    }
}
