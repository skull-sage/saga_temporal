package com.saga.orchestrator.application;

import com.saga.orchestrator.domain.OrderRequest;
import com.saga.orchestrator.infrastructure.DownstreamClients;
import com.saga.orchestrator.infrastructure.OrderSagaRepository;
import io.temporal.activity.Activity;
import io.temporal.activity.ActivityInfo;
import io.temporal.failure.ApplicationFailure;
import io.temporal.spring.boot.ActivityImpl;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

@Component
@ActivityImpl(taskQueues = "order-saga-queue")
public class OrderActivitiesImpl implements OrderActivities {

    private static final Logger log = LoggerFactory.getLogger(OrderActivitiesImpl.class);

    private final DownstreamClients clients;
    private final OrderSagaRepository orderSagaRepository;

    public OrderActivitiesImpl(DownstreamClients clients, OrderSagaRepository orderSagaRepository) {
        this.clients = clients;
        this.orderSagaRepository = orderSagaRepository;
    }

    @Override
    public void reserveInventory(OrderRequest order) {
        withTracingContext(order.orderId(), workflowId -> {
            log.info("Reserving inventory for item={} qty={}", order.itemId(), order.quantity());
            clients.reserveInventory(order, workflowId);
        });
    }

    @Override
    public void releaseInventory(OrderRequest order) {
        withTracingContext(order.orderId(), workflowId -> {
            log.warn("COMPENSATION: Releasing inventory for item={}", order.itemId());
            clients.releaseInventory(order, workflowId);
        });
    }

    @Override
    public void chargePayment(OrderRequest order) {
        withTracingContext(order.orderId(), workflowId -> {
            log.info("Charging payment customer={} amount={}", order.customerId(), order.amount());
            clients.chargePayment(order, workflowId);
        });
    }

    @Override
    public void refundPayment(OrderRequest order) {
        withTracingContext(order.orderId(), workflowId -> {
            log.warn("COMPENSATION: Refunding payment customer={} amount={}", order.customerId(), order.amount());
            clients.refundPayment(order, workflowId);
        });
    }

    @Override
    public void scheduleShipping(OrderRequest order) {
        withTracingContext(order.orderId(), workflowId -> {
            log.info("Scheduling shipping for order={} address={}", order.orderId(), order.shippingAddress());
            clients.scheduleShipping(order, workflowId);
        });
    }

    @Override
    public void cancelShipping(OrderRequest order) {
        withTracingContext(order.orderId(), workflowId -> {
            log.warn("COMPENSATION: Cancelling shipping for order={}", order.orderId());
            clients.cancelShipping(order, workflowId);
        });
    }

    @Override
    public void markOrderCompleted(String orderId) {
        withTracingContext(orderId, workflowId -> {
            orderSagaRepository.findById(orderId).ifPresent(saga -> {
                saga.markCompleted();
                orderSagaRepository.save(saga);
            });
            log.info("Marked order={} as COMPLETED", orderId);
        });
    }

    @Override
    public void markOrderCompensated(String orderId, String reason) {
        withTracingContext(orderId, workflowId -> {
            orderSagaRepository.findById(orderId).ifPresent(saga -> {
                saga.markCompensated(reason);
                orderSagaRepository.save(saga);
            });
            log.warn("Marked order={} as COMPENSATED reason={}", orderId, reason);
        });
    }

    private void withTracingContext(String orderId, Consumer<String> action) {
        ActivityInfo info = Activity.getExecutionContext().getInfo();
        String workflowId = info.getWorkflowId();
        try (var ignored1 = MDC.putCloseable("workflowId", workflowId);
             var ignored2 = MDC.putCloseable("activityId", info.getActivityId());
             var ignored3 = MDC.putCloseable("attempt", String.valueOf(info.getAttempt()));
             var ignored4 = MDC.putCloseable("orderId", orderId)) {
            action.accept(workflowId);
        } catch (HttpClientErrorException ex) {
            // 4xx from downstream domain service is a non-retryable business failure
            throw ApplicationFailure.newNonRetryableFailure(
                ex.getResponseBodyAsString(),
                "BusinessValidationError"
            );
        }
    }
}
