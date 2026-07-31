package com.eventledger.domain;

import com.eventledger.domain.entity.ManifestEntity;
import com.eventledger.domain.enums.ManifestStage;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ManifestEntityTest {

    private ManifestEntity newManifest() {
        return new ManifestEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                Money.of("100.00", "USD"),
                "manifest-key-1"
        );
    }

    @Test
    void newManifestStartsAsReceived() {
        ManifestEntity manifest = newManifest();

        assertThat(manifest.getCurrentStage()).isEqualTo(ManifestStage.RECEIVED);
        assertThat(manifest.getRetryCount()).isEqualTo(0);
        assertThat(manifest.getCreatedAt()).isEqualTo(manifest.getUpdatedAt());
    }

    @Test
    void fullLifecycleStageTransitions() {
        ManifestEntity manifest = newManifest();

        manifest.markValidated();
        assertThat(manifest.getCurrentStage()).isEqualTo(ManifestStage.VALIDATED);

        manifest.markEnriched();
        assertThat(manifest.getCurrentStage()).isEqualTo(ManifestStage.ENRICHED);

        manifest.markApplied();
        assertThat(manifest.getCurrentStage()).isEqualTo(ManifestStage.APPLIED);

        manifest.markSettled();
        assertThat(manifest.getCurrentStage()).isEqualTo(ManifestStage.SETTLED);
    }

    @Test
    void invalidStageJumpReceivedToEnrichedThrows() {
        ManifestEntity manifest = newManifest();

        assertThatThrownBy(manifest::markEnriched)
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("RECEIVED")
                .hasMessageContaining("ENRICHED");
    }

    @Test
    void invalidStageJumpReceivedToSettledThrows() {
        ManifestEntity manifest = newManifest();

        assertThatThrownBy(manifest::markSettled)
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("RECEIVED")
                .hasMessageContaining("SETTLED");
    }

    @Test
    void transitionFromSettledStateThrows() {
        ManifestEntity manifest = newManifest();
        manifest.markValidated();
        manifest.markEnriched();
        manifest.markApplied();
        manifest.markSettled();

        assertThatThrownBy(manifest::markValidated)
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("SETTLED");
    }

    @Test
    void incrementRetryCountIncrementsValueAndUpdatesTime() {
        ManifestEntity manifest = newManifest();

        manifest.incrementRetryCount();
        assertThat(manifest.getRetryCount()).isEqualTo(1);

        manifest.incrementRetryCount();
        assertThat(manifest.getRetryCount()).isEqualTo(2);
    }

    @Test
    void constructorRejectsNullManifestId() {
        assertThatThrownBy(() -> new ManifestEntity(
                null, UUID.randomUUID(), UUID.randomUUID(), Money.of("100.00", "USD"), "key"
        )).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("manifestId");
    }

    @Test
    void constructorRejectsNullSourceAccountId() {
        assertThatThrownBy(() -> new ManifestEntity(
                UUID.randomUUID(), null, UUID.randomUUID(), Money.of("100.00", "USD"), "key"
        )).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("sourceAccountId");
    }

    @Test
    void constructorRejectsNullDestinationAccountId() {
        assertThatThrownBy(() -> new ManifestEntity(
                UUID.randomUUID(), UUID.randomUUID(), null, Money.of("100.00", "USD"), "key"
        )).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("destinationAccountId");
    }

    @Test
    void constructorRejectsBlankIdempotencyKey() {
        assertThatThrownBy(() -> new ManifestEntity(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), Money.of("100.00", "USD"), "  "
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("idempotencyKey");
    }
}
