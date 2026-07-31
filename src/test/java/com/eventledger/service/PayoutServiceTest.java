package com.eventledger.service;

import com.eventledger.domain.entity.Account;
import com.eventledger.domain.entity.LedgerEvent;
import com.eventledger.domain.entity.Payout;
import com.eventledger.domain.enums.AccountType;
import com.eventledger.domain.enums.EventType;
import com.eventledger.domain.enums.PayoutStatus;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.dto.request.TransitionPayoutRequest;
import com.eventledger.repository.AccountRepository;
import com.eventledger.repository.LedgerEventRepository;
import com.eventledger.repository.PayoutRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayoutServiceTest {

    @Mock
    private PayoutRepository payoutRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LedgerEventRepository ledgerEventRepository;

    private PayoutServiceImpl payoutService;

    @BeforeEach
    void setUp() {
        payoutService = new PayoutServiceImpl(payoutRepository, accountRepository, ledgerEventRepository);
    }

    @Test
    void transitionPayout_persistsPayoutTransitionAuditEvent() {
        UUID payoutId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Payout payout = new Payout(payoutId, accountId, Money.of("100.00", "USD"), "payout-key-1");

        when(payoutRepository.findById(payoutId)).thenReturn(Optional.of(payout));
        when(payoutRepository.save(any(Payout.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransitionPayoutRequest request = new TransitionPayoutRequest(PayoutStatus.PROCESSING, null, null);

        Payout result = payoutService.transitionPayout(payoutId, request);

        assertThat(result.getStatus()).isEqualTo(PayoutStatus.PROCESSING);

        verify(ledgerEventRepository).save(argThat((LedgerEvent event) ->
                event.getEventType() == EventType.PAYOUT_TRANSITION &&
                        event.getAccountId().equals(accountId) &&
                        event.getTransactionId().equals(payoutId) &&
                        "PENDING->PROCESSING".equals(event.getMetadata()) &&
                        event.getAmount().compareTo(Money.of("100.00", "USD").getAmount()) == 0
        ));
    }
}
