package com.saga.orchestrator.infrastructure;

import com.saga.orchestrator.domain.OrderSaga;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderSagaRepository extends JpaRepository<OrderSaga, String> {
    Optional<OrderSaga> findByWorkflowId(String workflowId);
}
