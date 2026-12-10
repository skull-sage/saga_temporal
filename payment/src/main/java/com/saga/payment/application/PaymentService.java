package com.saga.payment.application;

import com.saga.payment.domain.PaymentAccount;
import com.saga.payment.domain.PaymentStatus;
import com.saga.payment.domain.PaymentTransaction;
import com.saga.payment.infrastructure.PaymentAccountRepository;
import com.saga.payment.infrastructure.PaymentTransactionRepository;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final PaymentAccountRepository accountRepository;
    private final PaymentTransactionRepository transactionRepository;

    public PaymentService(
        PaymentAccountRepository accountRepository,
        PaymentTransactionRepository transactionRepository
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public PaymentTransaction chargePayment(String orderId, String customerId, BigDecimal amount) {
        var existing = transactionRepository.findById(orderId);
        if (existing.isPresent()) {
            return existing.get();
        }

        PaymentAccount account = accountRepository.findByIdForUpdate(customerId)
            .orElseThrow(() -> new IllegalArgumentException("Customer account not found: " + customerId));

        account.charge(amount);
        accountRepository.save(account);

        PaymentTransaction tx = new PaymentTransaction(orderId, customerId, amount, PaymentStatus.CHARGED);
        return transactionRepository.save(tx);
    }

    @Transactional
    public PaymentTransaction refundPayment(String orderId) {
        var existingOpt = transactionRepository.findById(orderId);
        if (existingOpt.isEmpty()) {
            return null;
        }
        PaymentTransaction tx = existingOpt.get();
        if (tx.getStatus() == PaymentStatus.REFUNDED) {
            return tx;
        }

        PaymentAccount account = accountRepository.findByIdForUpdate(tx.getCustomerId())
            .orElseThrow(() -> new IllegalArgumentException("Customer account not found: " + tx.getCustomerId()));

        account.refund(tx.getAmount());
        accountRepository.save(account);

        tx.markRefunded();
        return transactionRepository.save(tx);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getState() {
        return Map.of(
            "accounts", accountRepository.findAll(),
            "transactions", transactionRepository.findAll()
        );
    }
}
