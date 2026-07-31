package com.eventledger.service;

import com.eventledger.config.ApexLedgerConfig;
import com.eventledger.domain.entity.Account;
import com.eventledger.domain.entity.LedgerEvent;
import com.eventledger.domain.entity.ManifestEntity;
import com.eventledger.domain.enums.EventType;
import com.eventledger.domain.enums.ManifestStage;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.domain.valueobject.SupportedCurrency;
import com.eventledger.dto.request.ProcessManifestRequest;
import com.eventledger.dto.response.ManifestResponse;
import com.eventledger.exception.AccountNotFoundException;
import com.eventledger.exception.CurrencyMismatchException;
import com.eventledger.repository.AccountRepository;
import com.eventledger.repository.LedgerEventRepository;
import com.eventledger.repository.ManifestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
public class ManifestServiceImpl implements ManifestService {

    private final ManifestRepository manifestRepository;
    private final AccountRepository accountRepository;
    private final PostingService postingService;
    private final LedgerEventRepository ledgerEventRepository;
    private final ApexLedgerConfig config;

    public ManifestServiceImpl(
            ManifestRepository manifestRepository,
            AccountRepository accountRepository,
            PostingService postingService,
            LedgerEventRepository ledgerEventRepository,
            ApexLedgerConfig config) {
        this.manifestRepository = manifestRepository;
        this.accountRepository = accountRepository;
        this.postingService = postingService;
        this.ledgerEventRepository = ledgerEventRepository;
        this.config = config;
    }

    @Override
    @Transactional
    public ManifestResponse processManifest(ProcessManifestRequest request) {
        Optional<ManifestEntity> existing = manifestRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existing.isPresent()) {
            ManifestEntity manifest = existing.get();
            return new ManifestResponse(
                    manifest.getManifestId(),
                    manifest.getCurrentStage(),
                    manifest.getCurrentStage() == ManifestStage.SETTLED,
                    "Manifest already processed"
            );
        }

        Money money = Money.of(request.amount(), request.currency());
        UUID manifestId = request.manifestId() != null ? request.manifestId() : UUID.randomUUID();
        ManifestEntity manifest = new ManifestEntity(
                manifestId,
                request.sourceAccountId(),
                request.destinationAccountId(),
                money,
                request.idempotencyKey()
        );
        manifest = manifestRepository.save(manifest);

        int maxRetries = config.manifestProcessing().maxRetryAttempts();

        while (manifest.getCurrentStage() != ManifestStage.SETTLED) {
            try {
                if (manifest.getCurrentStage() == ManifestStage.RECEIVED) {
                    validateManifest(manifest);
                    ManifestStage oldStage = manifest.getCurrentStage();
                    manifest.markValidated();
                    manifest = manifestRepository.save(manifest);
                    recordManifestAuditEvent(manifest, oldStage, manifest.getCurrentStage());
                } else if (manifest.getCurrentStage() == ManifestStage.VALIDATED) {
                    // Placeholder for external enrichment / fraud-check calls in a real system
                    ManifestStage oldStage = manifest.getCurrentStage();
                    manifest.markEnriched();
                    manifest = manifestRepository.save(manifest);
                    recordManifestAuditEvent(manifest, oldStage, manifest.getCurrentStage());
                } else if (manifest.getCurrentStage() == ManifestStage.ENRICHED) {
                    postingService.postTransaction(
                            manifest.getSourceAccountId(),
                            manifest.getDestinationAccountId(),
                            Money.of(manifest.getAmount(), manifest.getCurrency()),
                            manifest.getIdempotencyKey(),
                            "Manifest " + manifest.getManifestId()
                    );
                    ManifestStage oldStage = manifest.getCurrentStage();
                    manifest.markApplied();
                    manifest = manifestRepository.save(manifest);
                    recordManifestAuditEvent(manifest, oldStage, manifest.getCurrentStage());
                } else if (manifest.getCurrentStage() == ManifestStage.APPLIED) {
                    ManifestStage oldStage = manifest.getCurrentStage();
                    manifest.markSettled();
                    manifest = manifestRepository.save(manifest);
                    recordManifestAuditEvent(manifest, oldStage, manifest.getCurrentStage());
                }
            } catch (Exception ex) {
                manifest.incrementRetryCount();
                manifest = manifestRepository.save(manifest);
                if (manifest.getRetryCount() >= maxRetries) {
                    if (ex instanceof RuntimeException runtimeException) {
                        throw runtimeException;
                    }
                    throw new RuntimeException("Manifest processing failed at stage " + manifest.getCurrentStage(), ex);
                }
            }
        }

        return new ManifestResponse(
                manifest.getManifestId(),
                manifest.getCurrentStage(),
                manifest.getCurrentStage() == ManifestStage.SETTLED,
                "Manifest processed successfully"
        );
    }

    private void recordManifestAuditEvent(ManifestEntity manifest, ManifestStage oldStage, ManifestStage newStage) {
        String metadata = oldStage.name() + "->" + newStage.name();
        String auditKey = manifest.getIdempotencyKey() + ":" + metadata;
        Money money = Money.of(manifest.getAmount(), manifest.getCurrency());
        LedgerEvent auditEvent = new LedgerEvent(
                UUID.randomUUID(),
                manifest.getSourceAccountId(),
                manifest.getManifestId(),
                money,
                EventType.MANIFEST_STAGE,
                auditKey,
                null,
                metadata
        );
        ledgerEventRepository.save(auditEvent);
    }

    private void validateManifest(ManifestEntity manifest) {
        if (manifest.getSourceAccountId().equals(manifest.getDestinationAccountId())) {
            throw new IllegalArgumentException("Source and destination accounts must be different");
        }

        Account source = accountRepository.findById(manifest.getSourceAccountId())
                .orElseThrow(() -> new AccountNotFoundException(manifest.getSourceAccountId()));
        Account destination = accountRepository.findById(manifest.getDestinationAccountId())
                .orElseThrow(() -> new AccountNotFoundException(manifest.getDestinationAccountId()));

        SupportedCurrency.validate(manifest.getCurrency());

        if (!source.getCurrency().equalsIgnoreCase(manifest.getCurrency())) {
            throw new CurrencyMismatchException(source.getCurrency(), manifest.getCurrency());
        }
        if (!destination.getCurrency().equalsIgnoreCase(manifest.getCurrency())) {
            throw new CurrencyMismatchException(destination.getCurrency(), manifest.getCurrency());
        }
    }
}
