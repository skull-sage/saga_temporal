package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.ComplianceDecision;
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
public class ComplianceOrderSagaWorkflowImpl implements ComplianceOrderSagaWorkflow {

    private static final Logger log = Workflow.getLogger(ComplianceOrderSagaWorkflowImpl.class);
    private static final Duration REVIEW_TIMEOUT = Duration.ofHours(48);

    private static final ActivityOptions DEFAULT_ACTIVITY_OPTIONS = ActivityOptions.newBuilder()
        .setStartToCloseTimeout(Duration.ofSeconds(10))
        .setRetryOptions(RetryOptions.newBuilder()
            .setMaximumAttempts(3)
            .setInitialInterval(Duration.ofSeconds(1))
            .build())
        .build();

    private final OrderActivities orderActivities =
        Workflow.newActivityStub(OrderActivities.class, DEFAULT_ACTIVITY_OPTIONS);

    private final ComplianceActivities complianceActivities =
        Workflow.newActivityStub(ComplianceActivities.class, DEFAULT_ACTIVITY_OPTIONS);

    private ComplianceDecision decision;
    private String stage = "STARTED";

    @Override
    public String processOrderWithCompliance(OrderRequest order) {
        Saga saga = new Saga(new Saga.Options.Builder().setParallelCompensation(false).build());

        try {
            log.info("Starting Compliance Order Saga for orderId={}", order.orderId());

            // Step 1: Reserve Inventory
            saga.addCompensation(orderActivities::releaseInventory, order);
            orderActivities.reserveInventory(order);

            // Step 2: Create Compliance Ticket in independent compliance service
            complianceActivities.createComplianceReview(order);
            stage = "WAITING_FOR_REVIEW";
            log.info("Workflow paused awaiting RabbitMQ-relayed compliance signal for orderId={}", order.orderId());

            // Step 3: Durable Wait for Signal (or 48h timeout)
            boolean decided = Workflow.await(REVIEW_TIMEOUT, () -> decision != null);

            if (!decided) {
                stage = "TIMED_OUT";
                log.warn("Compliance review timed out for orderId={}, compensating...", order.orderId());
                complianceActivities.markComplianceTimedOut(order.orderId());
                saga.compensate();
                orderActivities.markOrderCompensated(order.orderId(), "Compliance review timed out");
                return "TIMED_OUT";
            }

            if (!decision.approved()) {
                stage = "REJECTED";
                log.warn("Compliance review REJECTED for orderId={} by reviewer={}, compensating...",
                    order.orderId(), decision.reviewerId());
                saga.compensate();
                orderActivities.markOrderCompensated(
                    order.orderId(), "Compliance rejected: " + decision.notes()
                );
                return "REJECTED";
            }

            // Step 4: Approved -> Charge Payment & Schedule Shipping
            stage = "APPROVED";
            log.info("Compliance review APPROVED for orderId={} by reviewer={}, resuming Saga...",
                order.orderId(), decision.reviewerId());

            saga.addCompensation(orderActivities::refundPayment, order);
            orderActivities.chargePayment(order);

            saga.addCompensation(orderActivities::cancelShipping, order);
            orderActivities.scheduleShipping(order);

            orderActivities.markOrderCompleted(order.orderId());
            stage = "COMPLETED";
            log.info("Compliance Order Saga completed for orderId={}", order.orderId());
            return "COMPLETED";

        } catch (ActivityFailure e) {
            stage = "COMPENSATED";
            String reason = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
            log.error("Compliance Order Saga failed at step [{}], compensating...", e.getActivityType(), e);
            saga.compensate();
            orderActivities.markOrderCompensated(order.orderId(), reason);
            throw e;
        }
    }

    @Override
    public void submitComplianceDecision(ComplianceDecision decision) {
        if (this.decision == null) {
            this.decision = decision;
        }
    }

    @Override
    public String getComplianceStage() {
        return stage;
    }
}
