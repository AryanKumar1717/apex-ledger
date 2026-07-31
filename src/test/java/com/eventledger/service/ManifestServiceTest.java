package com.eventledger.service;

import com.eventledger.config.ApexLedgerConfig;
import com.eventledger.domain.entity.Account;
import com.eventledger.domain.entity.JournalEntry;
import com.eventledger.domain.entity.LedgerEvent;
import com.eventledger.domain.entity.ManifestEntity;
import com.eventledger.domain.enums.AccountType;
import com.eventledger.domain.enums.EventType;
import com.eventledger.domain.enums.ManifestStage;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.dto.request.ProcessManifestRequest;
import com.eventledger.dto.response.ManifestResponse;
import com.eventledger.exception.AccountNotFoundException;
import com.eventledger.repository.AccountRepository;
import com.eventledger.repository.LedgerEventRepository;
import com.eventledger.repository.ManifestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ManifestServiceTest {

    @Mock
    private ManifestRepository manifestRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private PostingService postingService;

    @Mock
    private LedgerEventRepository ledgerEventRepository;

    private ApexLedgerConfig config;
    private ManifestServiceImpl manifestService;

    @BeforeEach
    void setUp() {
        config = new ApexLedgerConfig(
                new ApexLedgerConfig.BatchLock(30, 5000),
                new ApexLedgerConfig.ManifestProcessing(3, 500),
                new ApexLedgerConfig.Cleanup(300),
                new ApexLedgerConfig.Idempotency(30),
                new ApexLedgerConfig.Transaction(30)
        );
        manifestService = new ManifestServiceImpl(manifestRepository, accountRepository, postingService, ledgerEventRepository, config);
    }

    @Test
    void processManifest_successfulEndToEnd_recordsStageAuditEvents() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        UUID manifestId = UUID.randomUUID();
        String idempotencyKey = "manifest-idem-1";

        Account sourceAccount = new Account(sourceId, UUID.randomUUID(), AccountType.PLATFORM, "USD");
        Account destAccount = new Account(destId, UUID.randomUUID(), AccountType.MERCHANT, "USD");

        when(manifestRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.empty());
        when(accountRepository.findById(sourceId)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findById(destId)).thenReturn(Optional.of(destAccount));

        when(manifestRepository.save(any(ManifestEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        JournalEntry entry = JournalEntry.create(UUID.randomUUID(), idempotencyKey, Money.of("100.00", "USD"), sourceId, destId, "Manifest " + manifestId);
        when(postingService.postTransaction(eq(sourceId), eq(destId), eq(Money.of("100.00", "USD")), eq(idempotencyKey), anyString()))
                .thenReturn(entry);

        ProcessManifestRequest request = new ProcessManifestRequest(
                manifestId, sourceId, destId, new BigDecimal("100.00"), "USD", idempotencyKey, Map.of()
        );

        ManifestResponse response = manifestService.processManifest(request);

        assertThat(response.manifestId()).isEqualTo(manifestId);
        assertThat(response.finalStage()).isEqualTo(ManifestStage.SETTLED);
        assertThat(response.settled()).isTrue();

        verify(postingService, times(1)).postTransaction(eq(sourceId), eq(destId), eq(Money.of("100.00", "USD")), eq(idempotencyKey), anyString());

        // Verify 4 stage audit events (RECEIVED->VALIDATED, VALIDATED->ENRICHED, ENRICHED->APPLIED, APPLIED->SETTLED)
        verify(ledgerEventRepository, times(4)).save(argThat((LedgerEvent event) ->
                event.getEventType() == EventType.MANIFEST_STAGE &&
                        event.getAccountId().equals(sourceId) &&
                        event.getTransactionId().equals(manifestId) &&
                        event.getAmount().compareTo(new BigDecimal("100.00")) == 0
        ));
    }

    @Test
    void processManifest_idempotent_returnsExistingResultWithoutReprocessing() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        UUID manifestId = UUID.randomUUID();
        String idempotencyKey = "manifest-idem-2";

        ManifestEntity existingManifest = new ManifestEntity(manifestId, sourceId, destId, Money.of("50.00", "USD"), idempotencyKey);
        existingManifest.markValidated();
        existingManifest.markEnriched();
        existingManifest.markApplied();
        existingManifest.markSettled();

        when(manifestRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.of(existingManifest));

        ProcessManifestRequest request = new ProcessManifestRequest(
                manifestId, sourceId, destId, new BigDecimal("50.00"), "USD", idempotencyKey, Map.of()
        );

        ManifestResponse response = manifestService.processManifest(request);

        assertThat(response.manifestId()).isEqualTo(manifestId);
        assertThat(response.finalStage()).isEqualTo(ManifestStage.SETTLED);
        assertThat(response.settled()).isTrue();
        assertThat(response.message()).contains("already processed");

        verifyNoInteractions(postingService);
        verifyNoInteractions(ledgerEventRepository);
    }

    @Test
    void processManifest_failedValidation_doesNotAdvanceToEnriched() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        UUID manifestId = UUID.randomUUID();
        String idempotencyKey = "manifest-idem-3";

        when(manifestRepository.findByIdempotencyKey(idempotencyKey)).thenReturn(Optional.empty());
        when(accountRepository.findById(sourceId)).thenReturn(Optional.empty());
        when(manifestRepository.save(any(ManifestEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProcessManifestRequest request = new ProcessManifestRequest(
                manifestId, sourceId, destId, new BigDecimal("100.00"), "USD", idempotencyKey, Map.of()
        );

        assertThatThrownBy(() -> manifestService.processManifest(request))
                .isInstanceOf(AccountNotFoundException.class);

        verify(manifestRepository, atLeastOnce()).save(argThat(m -> m.getCurrentStage() == ManifestStage.RECEIVED));
        verifyNoInteractions(postingService);
        verifyNoInteractions(ledgerEventRepository);
    }
}
