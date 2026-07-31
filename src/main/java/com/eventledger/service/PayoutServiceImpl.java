package com.eventledger.service;

import com.eventledger.domain.entity.Account;
import com.eventledger.domain.entity.LedgerEvent;
import com.eventledger.domain.entity.Payout;
import com.eventledger.domain.enums.EventType;
import com.eventledger.domain.enums.PayoutStatus;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.dto.request.CreatePayoutRequest;
import com.eventledger.dto.request.TransitionPayoutRequest;
import com.eventledger.exception.AccountNotFoundException;
import com.eventledger.exception.CurrencyMismatchException;
import com.eventledger.exception.InvalidStateTransitionException;
import com.eventledger.exception.PayoutNotFoundException;
import com.eventledger.repository.AccountRepository;
import com.eventledger.repository.LedgerEventRepository;
import com.eventledger.repository.PayoutRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
public class PayoutServiceImpl implements PayoutService {

    private final PayoutRepository payoutRepository;
    private final AccountRepository accountRepository;
    private final LedgerEventRepository ledgerEventRepository;

    public PayoutServiceImpl(
            PayoutRepository payoutRepository,
            AccountRepository accountRepository,
            LedgerEventRepository ledgerEventRepository) {
        this.payoutRepository = payoutRepository;
        this.accountRepository = accountRepository;
        this.ledgerEventRepository = ledgerEventRepository;
    }

    @Override
    @Transactional
    public Payout createPayout(CreatePayoutRequest request) {
        Optional<Payout> existing = payoutRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existing.isPresent()) {
            return existing.get();
        }

        Account account = accountRepository.findById(request.accountId())
                .orElseThrow(() -> new AccountNotFoundException(request.accountId()));

        if (!account.getCurrency().equalsIgnoreCase(request.currency())) {
            throw new CurrencyMismatchException(account.getCurrency(), request.currency());
        }

        Money money = Money.of(request.amount(), request.currency());
        Payout payout = new Payout(
                UUID.randomUUID(),
                request.accountId(),
                money,
                request.idempotencyKey()
        );
        return payoutRepository.save(payout);
    }

    @Override
    @Transactional
    public Payout transitionPayout(UUID payoutId, TransitionPayoutRequest request) {
        Payout payout = payoutRepository.findById(payoutId)
                .orElseThrow(() -> new PayoutNotFoundException(payoutId));

        PayoutStatus oldStatus = payout.getStatus();
        PayoutStatus targetStatus = request.targetStatus();

        if (targetStatus == PayoutStatus.PROCESSING) {
            payout.markProcessing();
        } else if (targetStatus == PayoutStatus.SENT) {
            payout.markSent();
        } else if (targetStatus == PayoutStatus.CONFIRMED) {
            payout.markConfirmed();
        } else if (targetStatus == PayoutStatus.FAILED) {
            payout.fail(request.failureCode(), request.failureReason());
        } else {
            throw new InvalidStateTransitionException(payout.getStatus().name(), targetStatus != null ? targetStatus.name() : "NULL");
        }

        Payout savedPayout = payoutRepository.save(payout);

        String metadata = oldStatus.name() + "->" + savedPayout.getStatus().name();
        String auditKey = savedPayout.getIdempotencyKey() + ":" + metadata;
        Money money = Money.of(savedPayout.getAmount(), savedPayout.getCurrency());
        LedgerEvent auditEvent = new LedgerEvent(
                UUID.randomUUID(),
                savedPayout.getAccountId(),
                savedPayout.getPayoutId(),
                money,
                EventType.PAYOUT_TRANSITION,
                auditKey,
                null,
                metadata
        );
        ledgerEventRepository.save(auditEvent);

        return savedPayout;
    }

    @Override
    @Transactional(readOnly = true)
    public Payout getPayout(UUID payoutId) {
        return payoutRepository.findById(payoutId)
                .orElseThrow(() -> new PayoutNotFoundException(payoutId));
    }
}
