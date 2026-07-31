package com.eventledger.domain.entity;

import com.eventledger.domain.enums.ManifestStage;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.exception.InvalidStateTransitionException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(
        name = "manifests",
        indexes = {
                @Index(name = "idx_manifests_idempotency_key", columnList = "idempotency_key"),
                @Index(name = "idx_manifests_current_stage", columnList = "current_stage")
        }
)
public class ManifestEntity {

    private static final Map<ManifestStage, Set<ManifestStage>> ALLOWED_TRANSITIONS;

    static {
        ALLOWED_TRANSITIONS = new EnumMap<>(ManifestStage.class);
        ALLOWED_TRANSITIONS.put(ManifestStage.RECEIVED, EnumSet.of(ManifestStage.VALIDATED));
        ALLOWED_TRANSITIONS.put(ManifestStage.VALIDATED, EnumSet.of(ManifestStage.ENRICHED));
        ALLOWED_TRANSITIONS.put(ManifestStage.ENRICHED, EnumSet.of(ManifestStage.APPLIED));
        ALLOWED_TRANSITIONS.put(ManifestStage.APPLIED, EnumSet.of(ManifestStage.SETTLED));
        ALLOWED_TRANSITIONS.put(ManifestStage.SETTLED, EnumSet.noneOf(ManifestStage.class));
    }

    @Id
    @Column(name = "manifest_id", nullable = false, updatable = false)
    private UUID manifestId;

    @Column(name = "source_account_id", nullable = false, updatable = false)
    private UUID sourceAccountId;

    @Column(name = "destination_account_id", nullable = false, updatable = false)
    private UUID destinationAccountId;

    @Column(name = "idempotency_key", nullable = false, unique = true, updatable = false, length = 255)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_stage", nullable = false, length = 20)
    private ManifestStage currentStage;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4, updatable = false)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ManifestEntity() {
    }

    public ManifestEntity(UUID manifestId, UUID sourceAccountId, UUID destinationAccountId, Money money, String idempotencyKey) {
        Objects.requireNonNull(manifestId, "manifestId must not be null");
        Objects.requireNonNull(sourceAccountId, "sourceAccountId must not be null");
        Objects.requireNonNull(destinationAccountId, "destinationAccountId must not be null");
        Objects.requireNonNull(money, "money must not be null");
        if (!money.isPositive()) {
            throw new IllegalArgumentException("Manifest amount must be positive");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey must not be blank");
        }
        this.manifestId = manifestId;
        this.sourceAccountId = sourceAccountId;
        this.destinationAccountId = destinationAccountId;
        this.amount = money.getAmount();
        this.currency = money.getCurrency().getCurrencyCode();
        this.idempotencyKey = idempotencyKey;
        this.currentStage = ManifestStage.RECEIVED;
        this.retryCount = 0;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markValidated() {
        transition(ManifestStage.VALIDATED);
    }

    public void markEnriched() {
        transition(ManifestStage.ENRICHED);
    }

    public void markApplied() {
        transition(ManifestStage.APPLIED);
    }

    public void markSettled() {
        transition(ManifestStage.SETTLED);
    }

    public void incrementRetryCount() {
        this.retryCount++;
        this.updatedAt = Instant.now();
    }

    private void transition(ManifestStage newStage) {
        Set<ManifestStage> allowed = ALLOWED_TRANSITIONS.getOrDefault(this.currentStage, EnumSet.noneOf(ManifestStage.class));
        if (!allowed.contains(newStage)) {
            throw new InvalidStateTransitionException(this.currentStage.name(), newStage.name());
        }
        this.currentStage = newStage;
        this.updatedAt = Instant.now();
    }

    public UUID getManifestId() {
        return manifestId;
    }

    public UUID getSourceAccountId() {
        return sourceAccountId;
    }

    public UUID getDestinationAccountId() {
        return destinationAccountId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public ManifestStage getCurrentStage() {
        return currentStage;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
