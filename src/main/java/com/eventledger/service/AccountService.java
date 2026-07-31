package com.eventledger.service;

import com.eventledger.domain.entity.Account;
import com.eventledger.dto.request.CreateAccountRequest;

import java.util.UUID;

public interface AccountService {

    Account createAccount(CreateAccountRequest request);

    Account getAccount(UUID accountId);
}
