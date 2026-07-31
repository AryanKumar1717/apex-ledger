package com.eventledger.service;

import com.eventledger.domain.entity.Account;
import com.eventledger.dto.request.CreateAccountRequest;
import com.eventledger.exception.AccountNotFoundException;
import com.eventledger.repository.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;

    public AccountServiceImpl(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    @Transactional
    public Account createAccount(CreateAccountRequest request) {
        Account account = new Account(
                UUID.randomUUID(),
                request.ownerId(),
                request.accountType(),
                request.currency()
        );
        return accountRepository.save(account);
    }

    @Override
    @Transactional(readOnly = true)
    public Account getAccount(UUID accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }
}
