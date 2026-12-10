package com.saga.compliance.infrastructure;

import com.saga.compliance.domain.ComplianceReview;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceReviewRepository extends JpaRepository<ComplianceReview, String> {
}
