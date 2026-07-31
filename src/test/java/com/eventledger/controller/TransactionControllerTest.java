package com.eventledger.controller;

import com.eventledger.domain.entity.JournalEntry;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.service.PostingService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PostingService postingService;

    @Test
    void postTransaction_returns201Created() throws Exception {
        UUID debitId = UUID.randomUUID();
        UUID creditId = UUID.randomUUID();
        UUID txId = UUID.randomUUID();
        Money amount = Money.of("50.00", "USD");

        JournalEntry entry = JournalEntry.create(txId, "idem-123", amount, debitId, creditId, "Test transaction");

        when(postingService.postTransaction(eq(debitId), eq(creditId), any(Money.class), eq("idem-123"), eq("Test transaction")))
                .thenReturn(entry);

        String jsonBody = """
                {
                    "debitAccountId": "%s",
                    "creditAccountId": "%s",
                    "amount": 50.00,
                    "currency": "USD",
                    "idempotencyKey": "idem-123",
                    "description": "Test transaction"
                }
                """.formatted(debitId, creditId);

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionId").value(txId.toString()))
                .andExpect(jsonPath("$.debitAccountId").value(debitId.toString()))
                .andExpect(jsonPath("$.creditAccountId").value(creditId.toString()))
                .andExpect(jsonPath("$.amount").value(50.0))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.idempotencyKey").value("idem-123"));
    }
}
