package com.eventledger.controller;

import com.eventledger.domain.entity.ReconciliationViolation;
import com.eventledger.dto.response.ReconciliationResult;
import com.eventledger.service.ReconciliationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReconciliationController.class)
class ReconciliationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReconciliationService reconciliationService;

    @Test
    void reconcileAccount_returns200Ok() throws Exception {
        UUID accountId = UUID.randomUUID();
        ReconciliationResult result = new ReconciliationResult(accountId, new BigDecimal("100.00"), new BigDecimal("100.00"), true, BigDecimal.ZERO);

        when(reconciliationService.reconcile(accountId)).thenReturn(result);

        mockMvc.perform(get("/api/reconciliation/accounts/{accountId}", accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.matches").value(true));
    }

    @Test
    void reconcileAllAccounts_returnsOnlyMismatched() throws Exception {
        UUID account1 = UUID.randomUUID();
        UUID account2 = UUID.randomUUID();
        ReconciliationResult result1 = new ReconciliationResult(account1, new BigDecimal("100.00"), new BigDecimal("100.00"), true, BigDecimal.ZERO);
        ReconciliationResult result2 = new ReconciliationResult(account2, new BigDecimal("100.00"), new BigDecimal("50.00"), false, new BigDecimal("50.00"));

        when(reconciliationService.reconcileAll()).thenReturn(List.of(result1, result2));

        mockMvc.perform(get("/api/reconciliation/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccountsChecked").value(2))
                .andExpect(jsonPath("$.discrepancyCount").value(1))
                .andExpect(jsonPath("$.mismatchedAccounts[0].accountId").value(account2.toString()))
                .andExpect(jsonPath("$.mismatchedAccounts[0].matches").value(false));
    }

    @Test
    void getOpenViolations_returns200Ok() throws Exception {
        UUID violationId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        ReconciliationViolation violation = new ReconciliationViolation(
                violationId, accountId, BigDecimal.ZERO, new BigDecimal("100.00"), new BigDecimal("-100.00")
        );

        when(reconciliationService.getOpenViolations()).thenReturn(List.of(violation));

        mockMvc.perform(get("/api/reconciliation/violations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].violationId").value(violationId.toString()))
                .andExpect(jsonPath("$[0].accountId").value(accountId.toString()))
                .andExpect(jsonPath("$[0].resolved").value(false));
    }

    @Test
    void resolveViolation_returns200Ok() throws Exception {
        UUID violationId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        ReconciliationViolation violation = new ReconciliationViolation(
                violationId, accountId, BigDecimal.ZERO, new BigDecimal("100.00"), new BigDecimal("-100.00")
        );
        violation.markResolved();

        when(reconciliationService.resolveViolation(violationId)).thenReturn(violation);

        mockMvc.perform(post("/api/reconciliation/violations/{violationId}/resolve", violationId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violationId").value(violationId.toString()))
                .andExpect(jsonPath("$.resolved").value(true));
    }
}
