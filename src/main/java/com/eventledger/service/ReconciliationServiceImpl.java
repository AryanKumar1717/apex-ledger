package com.eventledger.service;

import com.eventledger.domain.entity.Account;
import com.eventledger.domain.entity.ReconciliationViolation;
import com.eventledger.dto.response.ReconciliationResult;
import com.eventledger.exception.AccountNotFoundException;
import com.eventledger.exception.LedgerInvariantViolationException;
import com.eventledger.exception.ReconciliationViolationNotFoundException;
import com.eventledger.repository.AccountRepository;
import com.eventledger.repository.LedgerEventRepository;
import com.eventledger.repository.ReconciliationViolationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ReconciliationServiceImpl implements ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationServiceImpl.class);

    private final AccountRepository accountRepository;
    private final LedgerEventRepository ledgerEventRepository;
    private final ReconciliationViolationRepository violationRepository;

    public ReconciliationServiceImpl(
            AccountRepository accountRepository,
            LedgerEventRepository ledgerEventRepository,
            ReconciliationViolationRepository violationRepository) {
        this.accountRepository = accountRepository;
        this.ledgerEventRepository = ledgerEventRepository;
        this.violationRepository = violationRepository;
    }

    @Override
    @Transactional
    public ReconciliationResult reconcile(UUID accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));

        BigDecimal storedBalance = account.getBalance();
        BigDecimal computedBalance = ledgerEventRepository.calculateBalanceFromEvents(accountId);
        if (computedBalance == null) {
            computedBalance = BigDecimal.ZERO;
        }

        boolean matches = storedBalance.compareTo(computedBalance) == 0;
        BigDecimal discrepancy = storedBalance.subtract(computedBalance);

        if (!matches) {
            String msg = "Account %s stored balance %s does not match computed balance %s (discrepancy: %s)"
                    .formatted(accountId, storedBalance, computedBalance, discrepancy);
            LedgerInvariantViolationException ex = new LedgerInvariantViolationException(msg);
            log.warn("Reconciliation mismatch detected: {}", ex.getMessage());

            ReconciliationViolation violation = new ReconciliationViolation(
                    UUID.randomUUID(),
                    accountId,
                    storedBalance,
                    computedBalance,
                    discrepancy
            );
            violationRepository.save(violation);
        }

        return new ReconciliationResult(accountId, storedBalance, computedBalance, matches, discrepancy);
    }

    @Override
    @Transactional
    public List<ReconciliationResult> reconcileAll() {
        List<ReconciliationResult> results = new ArrayList<>();
        int pageSize = 100;
        Pageable pageable = PageRequest.of(0, pageSize);
        Page<Account> page;

        do {
            page = accountRepository.findAll(pageable);
            for (Account account : page.getContent()) {
                ReconciliationResult result = reconcile(account.getAccountId());
                results.add(result);
            }
            pageable = page.nextPageable();
        } while (page.hasNext());

        return results;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationViolation> getOpenViolations() {
        return violationRepository.findByResolvedFalseOrderByDetectedAtDesc();
    }

    @Override
    @Transactional
    public ReconciliationViolation resolveViolation(UUID violationId) {
        ReconciliationViolation violation = violationRepository.findById(violationId)
                .orElseThrow(() -> new ReconciliationViolationNotFoundException(violationId));

        violation.markResolved();
        return violationRepository.save(violation);
    }
}
