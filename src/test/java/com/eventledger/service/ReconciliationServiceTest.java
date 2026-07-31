package com.eventledger.service;

import com.eventledger.domain.entity.Account;
import com.eventledger.domain.enums.AccountType;
import com.eventledger.dto.response.ReconciliationResult;
import com.eventledger.exception.AccountNotFoundException;
import com.eventledger.repository.AccountRepository;
import com.eventledger.repository.LedgerEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReconciliationServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LedgerEventRepository ledgerEventRepository;

    private ReconciliationServiceImpl reconciliationService;

    @BeforeEach
    void setUp() {
        reconciliationService = new ReconciliationServiceImpl(accountRepository, ledgerEventRepository);
    }

    @Test
    void reconcile_whenStoredAndComputedBalancesAgree_returnsMatchesTrue() {
        UUID accountId = UUID.randomUUID();
        Account account = new Account(accountId, UUID.randomUUID(), AccountType.MERCHANT, "USD");
        // Initial balance is 0.00

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));
        when(ledgerEventRepository.calculateBalanceFromEvents(accountId)).thenReturn(new BigDecimal("0.0000"));

        ReconciliationResult result = reconciliationService.reconcile(accountId);

        assertThat(result.accountId()).isEqualTo(accountId);
        assertThat(result.matches()).isTrue();
        assertThat(result.discrepancy().compareTo(BigDecimal.ZERO)).isEqualTo(0);
    }

    @Test
    void reconcile_whenForcedMismatchByOrphanLedgerEvent_detectsMismatch() {
        UUID accountId = UUID.randomUUID();
        Account account = new Account(accountId, UUID.randomUUID(), AccountType.MERCHANT, "USD");
        // Stored balance is 0.0000, but orphan event computed balance is 50.0000

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));
        when(ledgerEventRepository.calculateBalanceFromEvents(accountId)).thenReturn(new BigDecimal("50.0000"));

        ReconciliationResult result = reconciliationService.reconcile(accountId);

        assertThat(result.accountId()).isEqualTo(accountId);
        assertThat(result.matches()).isFalse();
        assertThat(result.storedBalance().compareTo(new BigDecimal("0.0000"))).isEqualTo(0);
        assertThat(result.computedBalance().compareTo(new BigDecimal("50.0000"))).isEqualTo(0);
        assertThat(result.discrepancy().compareTo(new BigDecimal("-50.0000"))).isEqualTo(0);
    }

    @Test
    void reconcile_accountNotFound_throwsException() {
        UUID accountId = UUID.randomUUID();
        when(accountRepository.findById(accountId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reconciliationService.reconcile(accountId))
                .isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void reconcileAll_paginatesAccountsAndCollectsAllResults() {
        UUID accountId1 = UUID.randomUUID();
        UUID accountId2 = UUID.randomUUID();
        Account account1 = new Account(accountId1, UUID.randomUUID(), AccountType.MERCHANT, "USD");
        Account account2 = new Account(accountId2, UUID.randomUUID(), AccountType.PLATFORM, "USD");

        when(accountRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(account1, account2)));
        when(accountRepository.findById(accountId1)).thenReturn(Optional.of(account1));
        when(accountRepository.findById(accountId2)).thenReturn(Optional.of(account2));
        when(ledgerEventRepository.calculateBalanceFromEvents(accountId1)).thenReturn(BigDecimal.ZERO);
        when(ledgerEventRepository.calculateBalanceFromEvents(accountId2)).thenReturn(new BigDecimal("100.00"));

        List<ReconciliationResult> results = reconciliationService.reconcileAll();

        assertThat(results).hasSize(2);
        assertThat(results.get(0).matches()).isTrue();
        assertThat(results.get(1).matches()).isFalse();
    }
}
