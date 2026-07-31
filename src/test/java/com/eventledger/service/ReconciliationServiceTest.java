package com.eventledger.service;

import com.eventledger.domain.entity.Account;
import com.eventledger.domain.entity.ReconciliationViolation;
import com.eventledger.domain.enums.AccountType;
import com.eventledger.dto.response.ReconciliationResult;
import com.eventledger.exception.AccountNotFoundException;
import com.eventledger.exception.ReconciliationViolationNotFoundException;
import com.eventledger.repository.AccountRepository;
import com.eventledger.repository.LedgerEventRepository;
import com.eventledger.repository.ReconciliationViolationRepository;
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
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReconciliationServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LedgerEventRepository ledgerEventRepository;

    @Mock
    private ReconciliationViolationRepository violationRepository;

    private ReconciliationServiceImpl reconciliationService;

    @BeforeEach
    void setUp() {
        reconciliationService = new ReconciliationServiceImpl(accountRepository, ledgerEventRepository, violationRepository);
    }

    @Test
    void reconcile_whenStoredAndComputedBalancesAgree_returnsMatchesTrue_andNoViolationPersisted() {
        UUID accountId = UUID.randomUUID();
        Account account = new Account(accountId, UUID.randomUUID(), AccountType.MERCHANT, "USD");

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));
        when(ledgerEventRepository.calculateBalanceFromEvents(accountId)).thenReturn(new BigDecimal("0.0000"));

        ReconciliationResult result = reconciliationService.reconcile(accountId);

        assertThat(result.accountId()).isEqualTo(accountId);
        assertThat(result.matches()).isTrue();
        assertThat(result.discrepancy().compareTo(BigDecimal.ZERO)).isEqualTo(0);

        verifyNoInteractions(violationRepository);
    }

    @Test
    void reconcile_whenForcedMismatchByOrphanLedgerEvent_persistsReconciliationViolation() {
        UUID accountId = UUID.randomUUID();
        Account account = new Account(accountId, UUID.randomUUID(), AccountType.MERCHANT, "USD");

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));
        when(ledgerEventRepository.calculateBalanceFromEvents(accountId)).thenReturn(new BigDecimal("50.0000"));
        when(violationRepository.save(any(ReconciliationViolation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReconciliationResult result = reconciliationService.reconcile(accountId);

        assertThat(result.accountId()).isEqualTo(accountId);
        assertThat(result.matches()).isFalse();
        assertThat(result.storedBalance().compareTo(new BigDecimal("0.0000"))).isEqualTo(0);
        assertThat(result.computedBalance().compareTo(new BigDecimal("50.0000"))).isEqualTo(0);
        assertThat(result.discrepancy().compareTo(new BigDecimal("-50.0000"))).isEqualTo(0);

        verify(violationRepository).save(argThat((ReconciliationViolation violation) ->
                violation.getAccountId().equals(accountId) &&
                        violation.getStoredBalance().compareTo(new BigDecimal("0.0000")) == 0 &&
                        violation.getComputedBalance().compareTo(new BigDecimal("50.0000")) == 0 &&
                        violation.getDiscrepancy().compareTo(new BigDecimal("-50.0000")) == 0 &&
                        !violation.isResolved()
        ));
    }

    @Test
    void reconcile_accountNotFound_throwsException() {
        UUID accountId = UUID.randomUUID();
        when(accountRepository.findById(accountId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reconciliationService.reconcile(accountId))
                .isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void getOpenViolations_returnsOpenViolationsFromRepository() {
        ReconciliationViolation violation = new ReconciliationViolation(
                UUID.randomUUID(), UUID.randomUUID(), BigDecimal.ZERO, new BigDecimal("100.00"), new BigDecimal("-100.00")
        );
        when(violationRepository.findByResolvedFalseOrderByDetectedAtDesc()).thenReturn(List.of(violation));

        List<ReconciliationViolation> open = reconciliationService.getOpenViolations();

        assertThat(open).hasSize(1);
        assertThat(open.get(0).isResolved()).isFalse();
    }

    @Test
    void resolveViolation_marksViolationAsResolved() {
        UUID violationId = UUID.randomUUID();
        ReconciliationViolation violation = new ReconciliationViolation(
                violationId, UUID.randomUUID(), BigDecimal.ZERO, new BigDecimal("100.00"), new BigDecimal("-100.00")
        );
        when(violationRepository.findById(violationId)).thenReturn(Optional.of(violation));
        when(violationRepository.save(any(ReconciliationViolation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReconciliationViolation resolved = reconciliationService.resolveViolation(violationId);

        assertThat(resolved.isResolved()).isTrue();
        assertThat(resolved.getResolvedAt()).isNotNull();
    }

    @Test
    void resolveViolation_notFound_throwsException() {
        UUID violationId = UUID.randomUUID();
        when(violationRepository.findById(violationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reconciliationService.resolveViolation(violationId))
                .isInstanceOf(ReconciliationViolationNotFoundException.class);
    }
}
