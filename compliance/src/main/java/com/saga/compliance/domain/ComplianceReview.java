package com.saga.compliance.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "compliance_reviews")
public class ComplianceReview {

    @Id
    private String orderId;
    private String workflowId;
    private String customerId;
    private BigDecimal amount;
    private String originCountry;
    private String documentRefs;

    @Enumerated(EnumType.STRING)
    private ComplianceStatus status;

    private String reviewerId;
    private String notes;
    private Instant createdAt;
    private Instant reviewedAt;

    protected ComplianceReview() {
    }

    public ComplianceReview(
        String orderId,
        String workflowId,
        String customerId,
        BigDecimal amount,
        String originCountry,
        String documentRefs
    ) {
        this.orderId = orderId;
        this.workflowId = workflowId;
        this.customerId = customerId;
        this.amount = amount;
        this.originCountry = originCountry;
        this.documentRefs = documentRefs;
        this.status = ComplianceStatus.PENDING_REVIEW;
        this.createdAt = Instant.now();
    }

    public void recordDecision(ComplianceStatus status, String reviewerId, String notes) {
        this.status = status;
        this.reviewerId = reviewerId;
        this.notes = notes;
        this.reviewedAt = Instant.now();
    }

    public String getOrderId() {
        return orderId;
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getOriginCountry() {
        return originCountry;
    }

    public String getDocumentRefs() {
        return documentRefs;
    }

    public ComplianceStatus getStatus() {
        return status;
    }

    public String getReviewerId() {
        return reviewerId;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }
}
