package com.example.accountservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
// Security is covered separately in JwtSecurityTest; this class focuses on
// request handling/validation behavior, independent of auth.
@AutoConfigureMockMvc(addFilters = false)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void applyTransactionThenFetchBalance() throws Exception {
        Map<String, Object> body = Map.of(
                "eventId", "evt-ctrl-1",
                "type", "CREDIT",
                "amount", 100.0,
                "currency", "USD",
                "eventTimestamp", "2026-05-15T14:02:11Z"
        );

        mockMvc.perform(post("/accounts/acct-ctrl-1/transactions")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventId").value("evt-ctrl-1"));

        mockMvc.perform(get("/accounts/acct-ctrl-1/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(100.0));
    }

    @Test
    void rejectsInvalidAmount() throws Exception {
        Map<String, Object> body = Map.of(
                "eventId", "evt-ctrl-2",
                "type", "CREDIT",
                "amount", -5.0,
                "currency", "USD",
                "eventTimestamp", "2026-05-15T14:02:11Z"
        );

        mockMvc.perform(post("/accounts/acct-ctrl-2/transactions")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownAccountBalanceReturns404() throws Exception {
        mockMvc.perform(get("/accounts/does-not-exist/balance"))
                .andExpect(status().isNotFound());
    }

    @Test
    void healthEndpointReportsUp() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
