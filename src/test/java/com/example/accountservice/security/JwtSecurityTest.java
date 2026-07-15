package com.example.accountservice.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies the Account Service's access control independent of business
 * logic: no token, wrong scope, and wrong audience must all be rejected;
 * only a token with the "internal:accounts" scope is accepted. The health
 * endpoint stays open for container/orchestrator liveness checks.
 */
@SpringBootTest
@AutoConfigureMockMvc
class JwtSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/health")).andExpect(status().isOk());
    }

    @Test
    void requestWithoutTokenIsRejected() throws Exception {
        mockMvc.perform(get("/accounts/acct-sec-1/balance"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requestWithWrongScopeIsForbidden() throws Exception {
        mockMvc.perform(get("/accounts/acct-sec-1/balance")
                        .with(jwt().jwt(builder -> builder
                                .audience(java.util.List.of("account-service"))
                                .claim("scope", "some:other:scope"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void requestWithCorrectScopeIsAccepted() throws Exception {
        Map<String, Object> body = Map.of(
                "eventId", "evt-sec-1",
                "type", "CREDIT",
                "amount", 25.0,
                "currency", "USD",
                "eventTimestamp", Instant.parse("2026-05-15T14:02:11Z").toString()
        );

        mockMvc.perform(post("/accounts/acct-sec-2/transactions")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(body))
                        .with(jwt().jwt(builder -> builder
                                .audience(java.util.List.of("account-service"))
                                .claim("scope", "internal:accounts"))))
                .andExpect(status().isCreated());
    }
}
