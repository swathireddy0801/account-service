package com.example.accountservice.service;

import com.example.accountservice.dto.AccountDetailsResponse;
import com.example.accountservice.dto.BalanceResponse;
import com.example.accountservice.dto.TransactionRequest;
import com.example.accountservice.dto.TransactionResponse;
import com.example.accountservice.exception.AccountNotFoundException;
import com.example.accountservice.model.TransactionRecord;
import com.example.accountservice.model.TransactionType;
import com.example.accountservice.repository.TransactionRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final TransactionRepository transactionRepository;
    private final Counter transactionsAppliedCounter;
    private final Counter transactionsDuplicateCounter;

    public AccountService(TransactionRepository transactionRepository, MeterRegistry meterRegistry) {
        this.transactionRepository = transactionRepository;
        this.transactionsAppliedCounter = Counter.builder("account_service.transactions.applied")
                .description("Number of transactions successfully applied to accounts")
                .register(meterRegistry);
        this.transactionsDuplicateCounter = Counter.builder("account_service.transactions.duplicate")
                .description("Number of duplicate transaction submissions detected")
                .register(meterRegistry);
    }

    /**
     * Applies a transaction to an account. Idempotent on eventId: if the same
     * eventId was already applied, the original result is returned rather
     * than double-applying the transaction. Because balance is a simple sum
     * of credits minus debits, arrival order has no effect on the final
     * balance - out-of-order delivery is naturally tolerated here.
     */
    @Transactional
    public TransactionResponse applyTransaction(String accountId, TransactionRequest request) {
        var existing = transactionRepository.findByEventId(request.getEventId());
        if (existing.isPresent()) {
            transactionsDuplicateCounter.increment();
            log.info("Duplicate transaction detected, returning original. eventId={}", request.getEventId());
            return TransactionResponse.from(existing.get());
        }

        TransactionRecord record = new TransactionRecord(
                request.getEventId(),
                accountId,
                request.getType(),
                request.getAmount(),
                request.getCurrency(),
                request.getEventTimestamp()
        );
        TransactionRecord saved = transactionRepository.save(record);
        transactionsAppliedCounter.increment();
        log.info("Applied transaction. eventId={} accountId={} type={} amount={}",
                request.getEventId(), accountId, request.getType(), request.getAmount());
        return TransactionResponse.from(saved);
    }

    public BalanceResponse getBalance(String accountId) {
        List<TransactionRecord> transactions = transactionRepository.findByAccountIdOrderByEventTimestampDesc(accountId);
        if (transactions.isEmpty()) {
            throw new AccountNotFoundException(accountId);
        }
        BigDecimal balance = computeBalance(transactions);
        String currency = transactions.get(0).getCurrency();
        return new BalanceResponse(accountId, balance, currency);
    }

    public AccountDetailsResponse getAccountDetails(String accountId) {
        List<TransactionRecord> transactions = transactionRepository.findByAccountIdOrderByEventTimestampDesc(accountId);
        if (transactions.isEmpty()) {
            throw new AccountNotFoundException(accountId);
        }
        BigDecimal balance = computeBalance(transactions);
        List<TransactionResponse> recent = transactions.stream()
                .limit(20)
                .map(TransactionResponse::from)
                .toList();
        return new AccountDetailsResponse(accountId, balance, recent);
    }

    private BigDecimal computeBalance(List<TransactionRecord> transactions) {
        BigDecimal balance = BigDecimal.ZERO;
        for (TransactionRecord t : transactions) {
            balance = t.getType() == TransactionType.CREDIT
                    ? balance.add(t.getAmount())
                    : balance.subtract(t.getAmount());
        }
        return balance;
    }
}
