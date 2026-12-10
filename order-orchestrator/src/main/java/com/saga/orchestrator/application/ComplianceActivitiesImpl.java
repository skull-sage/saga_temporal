package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.ComplianceReviewRequestEvent;
import com.saga.orchestrator.domain.ComplianceTimeoutEvent;
import com.saga.orchestrator.domain.OrderRequest;
import com.saga.orchestrator.infrastructure.ComplianceDecisionListener;
import com.saga.orchestrator.infrastructure.OrderSagaRepository;
import io.temporal.activity.Activity;
import io.temporal.activity.ActivityInfo;
import io.temporal.spring.boot.ActivityImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@ActivityImpl(taskQueues = "order-saga-queue")
public class ComplianceActivitiesImpl implements ComplianceActivities {

    private static final Logger log = LoggerFactory.getLogger(ComplianceActivitiesImpl.class);

    private final RabbitTemplate rabbitTemplate;
    private final OrderSagaRepository orderSagaRepository;

    public ComplianceActivitiesImpl(RabbitTemplate rabbitTemplate, OrderSagaRepository orderSagaRepository) {
        this.rabbitTemplate = rabbitTemplate;
        this.orderSagaRepository = orderSagaRepository;
    }

    @Override
    public void createComplianceReview(OrderRequest order) {
        ActivityInfo info = Activity.getExecutionContext().getInfo();
        String workflowId = info.getWorkflowId();
        try (var ignored1 = MDC.putCloseable("workflowId", workflowId);
             var ignored2 = MDC.putCloseable("activityId", info.getActivityId());
             var ignored3 = MDC.putCloseable("attempt", String.valueOf(info.getAttempt()));
             var ignored4 = MDC.putCloseable("orderId", order.orderId())) {

            ComplianceReviewRequestEvent event = new ComplianceReviewRequestEvent(
                order.orderId(),
                workflowId,
                order.customerId(),
                order.amount(),
                order.originCountry() != null ? order.originCountry() : "UNKNOWN",
                order.documentRefs() != null ? order.documentRefs() : "NONE"
            );
            rabbitTemplate.convertAndSend(
                ComplianceDecisionListener.EXCHANGE_NAME,
                ComplianceDecisionListener.REVIEW_REQUEST_ROUTING_KEY,
                event
            );

            orderSagaRepository.findById(order.orderId()).ifPresent(saga -> {
                saga.markPendingCompliance();
                orderSagaRepository.save(saga);
            });
            log.info("Published RabbitMQ compliance review request for order={}", order.orderId());
        }
    }

    @Override
    public void markComplianceTimedOut(String orderId) {
        ActivityInfo info = Activity.getExecutionContext().getInfo();
        try (var ignored1 = MDC.putCloseable("workflowId", info.getWorkflowId());
             var ignored2 = MDC.putCloseable("activityId", info.getActivityId());
             var ignored3 = MDC.putCloseable("attempt", String.valueOf(info.getAttempt()));
             var ignored4 = MDC.putCloseable("orderId", orderId)) {

            rabbitTemplate.convertAndSend(
                ComplianceDecisionListener.EXCHANGE_NAME,
                ComplianceDecisionListener.REVIEW_TIMEOUT_ROUTING_KEY,
                new ComplianceTimeoutEvent(orderId)
            );
            log.warn("Published RabbitMQ compliance timeout event for order={}", orderId);
        }
    }
}
