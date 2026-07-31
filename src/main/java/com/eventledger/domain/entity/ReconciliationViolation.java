package com.eventledger.domain.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "reconciliation_violations",
        indexes = {
                @Index(name = "idx_reconcil_violations_account_id", columnList = "account_id"),
                @Index(name = "idx_reconcil_violations_resolved", columnList = "resolved")
        }
)
public class ReconciliationViolation {

    @Id
    @Column(name = "violation_id", nullable = false, updatable = false)
    private UUID violationId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "stored_balance", nullable = false, precision = 19, scale = 4, updatable = false)
    private BigDecimal storedBalance;

    @Column(name = "computed_balance", nullable = false, precision = 19, scale = 4, updatable = false)
    private BigDecimal computedBalance;

    @Column(name = "discrepancy", nullable = false, precision = 19, scale = 4, updatable = false)
    private BigDecimal discrepancy;

    @Column(name = "detected_at", nullable = false, updatable = false)
    private Instant detectedAt;

    @Column(name = "resolved", nullable = false)
    private boolean resolved;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected ReconciliationViolation() {
    }

    public ReconciliationViolation(UUID violationId, UUID accountId, BigDecimal storedBalance, BigDecimal computedBalance, BigDecimal discrepancy) {
        Objects.requireNonNull(violationId, "violationId must not be null");
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(storedBalance, "storedBalance must not be null");
        Objects.requireNonNull(computedBalance, "computedBalance must not be null");
        Objects.requireNonNull(discrepancy, "discrepancy must not be null");
        this.violationId = violationId;
        this.accountId = accountId;
        this.storedBalance = storedBalance;
        this.computedBalance = computedBalance;
        this.discrepancy = discrepancy;
        this.detectedAt = Instant.now();
        this.resolved = false;
        this.resolvedAt = null;
    }

    public void markResolved() {
        this.resolved = true;
        this.resolvedAt = Instant.now();
    }

    public UUID getViolationId() {
        return violationId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public BigDecimal getStoredBalance() {
        return storedBalance;
    }

    public BigDecimal getComputedBalance() {
        return computedBalance;
    }

    public BigDecimal getDiscrepancy() {
        return discrepancy;
    }

    public Instant getDetectedAt() {
        return detectedAt;
    }

    public boolean isResolved() {
        return resolved;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }
}
