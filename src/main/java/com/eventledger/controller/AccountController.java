package com.eventledger.controller;

import com.eventledger.domain.entity.Account;
import com.eventledger.domain.entity.LedgerEvent;
import com.eventledger.dto.request.CreateAccountRequest;
import com.eventledger.dto.response.AccountBalanceResponse;
import com.eventledger.repository.LedgerEventRepository;
import com.eventledger.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final LedgerEventRepository ledgerEventRepository;

    public AccountController(AccountService accountService, LedgerEventRepository ledgerEventRepository) {
        this.accountService = accountService;
        this.ledgerEventRepository = ledgerEventRepository;
    }

    @PostMapping
    public ResponseEntity<AccountBalanceResponse> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        Account account = accountService.createAccount(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(account));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountBalanceResponse> getAccount(@PathVariable UUID accountId) {
        Account account = accountService.getAccount(accountId);
        return ResponseEntity.ok(toResponse(account));
    }

    @GetMapping("/{accountId}/ledger-events")
    public ResponseEntity<Page<LedgerEvent>> getLedgerEvents(
            @PathVariable UUID accountId,
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        accountService.getAccount(accountId);
        Page<LedgerEvent> events = ledgerEventRepository.findByAccountIdOrderByCreatedAtDesc(accountId, pageable);
        return ResponseEntity.ok(events);
    }

    private AccountBalanceResponse toResponse(Account account) {
        return new AccountBalanceResponse(
                account.getAccountId(),
                account.getOwnerId(),
                account.getAccountType(),
                account.getBalance(),
                account.getCurrency(),
                account.getVersion(),
                account.getUpdatedAt()
        );
    }
}
