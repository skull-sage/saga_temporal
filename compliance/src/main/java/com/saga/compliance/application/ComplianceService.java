package com.saga.compliance.application;

import com.saga.compliance.domain.ComplianceDecisionEvent;
import com.saga.compliance.domain.ComplianceReview;
import com.saga.compliance.domain.ComplianceStatus;
import com.saga.compliance.infrastructure.ComplianceReviewRepository;
import com.saga.compliance.infrastructure.RabbitMqConfig;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ComplianceService {

    private final ComplianceReviewRepository repository;
    private final RabbitTemplate rabbitTemplate;

    public ComplianceService(ComplianceReviewRepository repository, RabbitTemplate rabbitTemplate) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Transactional
    public ComplianceReview createReview(
        String orderId,
        String workflowId,
        String customerId,
        BigDecimal amount,
        String originCountry,
        String documentRefs
    ) {
        return repository.findById(orderId).orElseGet(() -> repository.save(
            new ComplianceReview(
                orderId,
                workflowId,
                customerId,
                amount,
                originCountry != null ? originCountry : "UNKNOWN",
                documentRefs != null ? documentRefs : "NONE"
            )
        ));
    }

    @Transactional
    public ComplianceReview submitDecision(String orderId, boolean approved, String reviewerId, String notes) {
        ComplianceReview review = repository.findById(orderId)
            .orElseThrow(() -> new IllegalArgumentException("Compliance review not found for orderId: " + orderId));

        if (review.getStatus() != ComplianceStatus.PENDING_REVIEW) {
            return review;
        }

        ComplianceStatus status = approved ? ComplianceStatus.APPROVED : ComplianceStatus.REJECTED;
        review.recordDecision(status, reviewerId, notes);
        ComplianceReview saved = repository.save(review);

        ComplianceDecisionEvent event = new ComplianceDecisionEvent(
            saved.getOrderId(),
            saved.getWorkflowId(),
            approved,
            reviewerId,
            notes
        );
        rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, RabbitMqConfig.DECISION_ROUTING_KEY, event);
        return saved;
    }

    @Transactional
    public ComplianceReview markTimedOut(String orderId) {
        ComplianceReview review = repository.findById(orderId)
            .orElseThrow(() -> new IllegalArgumentException("Compliance review not found for orderId: " + orderId));
        if (review.getStatus() == ComplianceStatus.PENDING_REVIEW) {
            review.recordDecision(ComplianceStatus.TIMED_OUT, "SYSTEM", "Review timed out after 48 hours");
            return repository.save(review);
        }
        return review;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getState() {
        return Map.of("reviews", repository.findAll());
    }
}
