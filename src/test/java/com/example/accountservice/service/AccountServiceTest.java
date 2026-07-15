package com.example.accountservice.service;

import com.example.accountservice.dto.AccountDetailsResponse;
import com.example.accountservice.dto.BalanceResponse;
import com.example.accountservice.dto.TransactionRequest;
import com.example.accountservice.exception.AccountNotFoundException;
import com.example.accountservice.model.TransactionType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AccountServiceTest {

    @Autowired
    private AccountService accountService;

    private TransactionRequest request(String eventId, TransactionType type, String amount, Instant ts) {
        TransactionRequest r = new TransactionRequest();
        r.setEventId(eventId);
        r.setType(type);
        r.setAmount(new BigDecimal(amount));
        r.setCurrency("USD");
        r.setEventTimestamp(ts);
        return r;
    }

    @Test
    void appliesCreditsAndDebitsToComputeBalance() {
        Instant now = Instant.now();
        accountService.applyTransaction("acct-1", request("evt-1", TransactionType.CREDIT, "100.00", now));
        accountService.applyTransaction("acct-1", request("evt-2", TransactionType.DEBIT, "30.00", now.plusSeconds(1)));

        BalanceResponse balance = accountService.getBalance("acct-1");
        assertThat(balance.getBalance()).isEqualByComparingTo("70.00");
    }

    @Test
    void duplicateEventIdDoesNotDoubleApply() {
        Instant now = Instant.now();
        accountService.applyTransaction("acct-2", request("evt-dup", TransactionType.CREDIT, "50.00", now));
        accountService.applyTransaction("acct-2", request("evt-dup", TransactionType.CREDIT, "50.00", now));

        BalanceResponse balance = accountService.getBalance("acct-2");
        assertThat(balance.getBalance()).isEqualByComparingTo("50.00");
    }

    @Test
    void balanceIsCorrectRegardlessOfArrivalOrder() {
        Instant t1 = Instant.now();
        Instant t2 = t1.plus(1, ChronoUnit.HOURS);
        Instant t3 = t1.plus(2, ChronoUnit.HOURS);

        // Arrive out of order: t3 first, then t1, then t2
        accountService.applyTransaction("acct-3", request("evt-a", TransactionType.CREDIT, "10.00", t3));
        accountService.applyTransaction("acct-3", request("evt-b", TransactionType.CREDIT, "5.00", t1));
        accountService.applyTransaction("acct-3", request("evt-c", TransactionType.DEBIT, "2.00", t2));

        BalanceResponse balance = accountService.getBalance("acct-3");
        assertThat(balance.getBalance()).isEqualByComparingTo("13.00");
    }

    @Test
    void unknownAccountThrowsNotFound() {
        assertThatThrownBy(() -> accountService.getBalance("does-not-exist"))
                .isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void accountDetailsIncludesRecentTransactions() {
        Instant now = Instant.now();
        accountService.applyTransaction("acct-4", request("evt-x", TransactionType.CREDIT, "20.00", now));

        AccountDetailsResponse details = accountService.getAccountDetails("acct-4");
        assertThat(details.getBalance()).isEqualByComparingTo("20.00");
        assertThat(details.getRecentTransactions()).hasSize(1);
    }
}
