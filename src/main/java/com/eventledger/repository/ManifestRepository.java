package com.eventledger.repository;

import com.eventledger.domain.entity.ManifestEntity;
import com.eventledger.domain.enums.ManifestStage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ManifestRepository extends JpaRepository<ManifestEntity, UUID> {

    Optional<ManifestEntity> findByIdempotencyKey(String idempotencyKey);

    List<ManifestEntity> findByCurrentStage(ManifestStage currentStage);
}
