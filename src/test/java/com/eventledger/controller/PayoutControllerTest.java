package com.eventledger.controller;

import com.eventledger.domain.entity.Payout;
import com.eventledger.domain.enums.PayoutStatus;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.dto.request.CreatePayoutRequest;
import com.eventledger.dto.request.TransitionPayoutRequest;
import com.eventledger.exception.PayoutNotFoundException;
import com.eventledger.service.PayoutService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PayoutController.class)
class PayoutControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PayoutService payoutService;

    @Test
    void createPayout_returns201Created() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID payoutId = UUID.randomUUID();
        Money money = Money.of("100.00", "USD");
        Payout payout = new Payout(payoutId, accountId, money, "payout-key-1");

        when(payoutService.createPayout(any(CreatePayoutRequest.class))).thenReturn(payout);

        String jsonBody = """
                {
                    "accountId": "%s",
                    "amount": 100.00,
                    "currency": "USD",
                    "idempotencyKey": "payout-key-1"
                }
                """.formatted(accountId);

        mockMvc.perform(post("/api/payouts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.payoutId").value(payoutId.toString()))
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.idempotencyKey").value("payout-key-1"));
    }

    @Test
    void transitionPayout_returns200Ok() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID payoutId = UUID.randomUUID();
        Money money = Money.of("100.00", "USD");
        Payout payout = new Payout(payoutId, accountId, money, "payout-key-1");
        payout.markProcessing();

        when(payoutService.transitionPayout(eq(payoutId), any(TransitionPayoutRequest.class))).thenReturn(payout);

        String jsonBody = """
                {
                    "targetStatus": "PROCESSING"
                }
                """;

        mockMvc.perform(post("/api/payouts/{payoutId}/transitions", payoutId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payoutId").value(payoutId.toString()))
                .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    void getPayout_returns200Ok() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID payoutId = UUID.randomUUID();
        Money money = Money.of("100.00", "USD");
        Payout payout = new Payout(payoutId, accountId, money, "payout-key-1");

        when(payoutService.getPayout(payoutId)).thenReturn(payout);

        mockMvc.perform(get("/api/payouts/{payoutId}", payoutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payoutId").value(payoutId.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getPayout_notFound_returns404() throws Exception {
        UUID payoutId = UUID.randomUUID();
        when(payoutService.getPayout(payoutId)).thenThrow(new PayoutNotFoundException(payoutId));

        mockMvc.perform(get("/api/payouts/{payoutId}", payoutId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("payout-not-found"));
    }
}
