package com.saga.compliance.infrastructure;

import com.saga.compliance.application.ComplianceService;
import com.saga.compliance.domain.ComplianceReviewRequestEvent;
import com.saga.compliance.domain.ComplianceTimeoutEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ComplianceRequestListener {

    private static final Logger log = LoggerFactory.getLogger(ComplianceRequestListener.class);

    private final ComplianceService complianceService;

    public ComplianceRequestListener(ComplianceService complianceService) {
        this.complianceService = complianceService;
    }

    @RabbitListener(queues = RabbitMqConfig.REVIEW_REQUEST_QUEUE)
    public void onReviewRequest(ComplianceReviewRequestEvent event) {
        log.info("Received RabbitMQ review request order={} wf={} origin={}",
            event.orderId(), event.workflowId(), event.originCountry());
        complianceService.createReview(
            event.orderId(),
            event.workflowId(),
            event.customerId(),
            event.amount(),
            event.originCountry(),
            event.documentRefs()
        );
    }

    @RabbitListener(queues = RabbitMqConfig.REVIEW_TIMEOUT_QUEUE)
    public void onReviewTimeout(ComplianceTimeoutEvent event) {
        log.warn("Received RabbitMQ review timeout order={}", event.orderId());
        complianceService.markTimedOut(event.orderId());
    }
}
