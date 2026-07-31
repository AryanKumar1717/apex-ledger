package com.eventledger.controller;

import com.eventledger.domain.entity.Account;
import com.eventledger.domain.entity.LedgerEvent;
import com.eventledger.domain.enums.AccountType;
import com.eventledger.domain.enums.EventType;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.dto.request.CreateAccountRequest;
import com.eventledger.exception.AccountNotFoundException;
import com.eventledger.repository.LedgerEventRepository;
import com.eventledger.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AccountService accountService;

    @MockBean
    private LedgerEventRepository ledgerEventRepository;

    @Test
    void createAccount_returns201Created() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Account account = new Account(accountId, ownerId, AccountType.MERCHANT, "USD");

        when(accountService.createAccount(any(CreateAccountRequest.class))).thenReturn(account);

        String jsonBody = """
                {
                    "ownerId": "%s",
                    "accountType": "MERCHANT",
                    "currency": "USD"
                }
                """.formatted(ownerId);

        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.ownerId").value(ownerId.toString()))
                .andExpect(jsonPath("$.accountType").value("MERCHANT"))
                .andExpect(jsonPath("$.currency").value("USD"));
    }

    @Test
    void getAccount_returns200Ok() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Account account = new Account(accountId, ownerId, AccountType.MERCHANT, "USD");

        when(accountService.getAccount(accountId)).thenReturn(account);

        mockMvc.perform(get("/api/accounts/{accountId}", accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.currency").value("USD"));
    }

    @Test
    void getAccount_notFound_returns404() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(accountService.getAccount(accountId)).thenThrow(new AccountNotFoundException(accountId));

        mockMvc.perform(get("/api/accounts/{accountId}", accountId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("account-not-found"));
    }

    @Test
    void getLedgerEvents_returnsPaginatedEvents() throws Exception {
        UUID accountId = UUID.randomUUID();
        Account account = new Account(accountId, UUID.randomUUID(), AccountType.MERCHANT, "USD");
        when(accountService.getAccount(accountId)).thenReturn(account);

        LedgerEvent event = new LedgerEvent(
                UUID.randomUUID(), accountId, UUID.randomUUID(),
                Money.of("10.00", "USD"), EventType.CREDIT,
                "key-1", UUID.randomUUID(), null
        );

        when(ledgerEventRepository.findByAccountIdOrderByCreatedAtDesc(eq(accountId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(event)));

        mockMvc.perform(get("/api/accounts/{accountId}/ledger-events", accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.content[0].eventType").value("CREDIT"));
    }
}
