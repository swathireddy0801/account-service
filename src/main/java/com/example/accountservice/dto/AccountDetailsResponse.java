package com.example.accountservice.dto;

import java.math.BigDecimal;
import java.util.List;

public class AccountDetailsResponse {
    private String accountId;
    private BigDecimal balance;
    private List<TransactionResponse> recentTransactions;

    public AccountDetailsResponse(String accountId, BigDecimal balance, List<TransactionResponse> recentTransactions) {
        this.accountId = accountId;
        this.balance = balance;
        this.recentTransactions = recentTransactions;
    }

    public String getAccountId() {
        return accountId;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public List<TransactionResponse> getRecentTransactions() {
        return recentTransactions;
    }
}
