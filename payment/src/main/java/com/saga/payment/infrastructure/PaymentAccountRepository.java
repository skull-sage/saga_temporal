package com.saga.payment.infrastructure;

import com.saga.payment.domain.PaymentAccount;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PaymentAccountRepository extends JpaRepository<PaymentAccount, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM PaymentAccount a WHERE a.customerId = :customerId")
    Optional<PaymentAccount> findByIdForUpdate(String customerId);
}
