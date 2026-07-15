package com.example.accountservice.dto;

import com.example.accountservice.model.TransactionRecord;
import com.example.accountservice.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public class TransactionResponse {
    private String eventId;
    private String accountId;
    private TransactionType type;
    private BigDecimal amount;
    private String currency;
    private Instant eventTimestamp;
    private Instant appliedAt;

    public static TransactionResponse from(TransactionRecord record) {
        TransactionResponse r = new TransactionResponse();
        r.eventId = record.getEventId();
        r.accountId = record.getAccountId();
        r.type = record.getType();
        r.amount = record.getAmount();
        r.currency = record.getCurrency();
        r.eventTimestamp = record.getEventTimestamp();
        r.appliedAt = record.getAppliedAt();
        return r;
    }

    public String getEventId() {
        return eventId;
    }

    public String getAccountId() {
        return accountId;
    }

    public TransactionType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getEventTimestamp() {
        return eventTimestamp;
    }

    public Instant getAppliedAt() {
        return appliedAt;
    }
}
