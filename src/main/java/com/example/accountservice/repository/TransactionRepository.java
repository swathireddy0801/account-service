package com.example.accountservice.repository;

import com.example.accountservice.model.TransactionRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<TransactionRecord, Long> {

    Optional<TransactionRecord> findByEventId(String eventId);

    List<TransactionRecord> findByAccountIdOrderByEventTimestampDesc(String accountId);

    boolean existsByAccountId(String accountId);
}
