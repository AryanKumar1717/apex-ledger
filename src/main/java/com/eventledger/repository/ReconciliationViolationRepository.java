package com.eventledger.repository;

import com.eventledger.domain.entity.ReconciliationViolation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReconciliationViolationRepository extends JpaRepository<ReconciliationViolation, UUID> {

    List<ReconciliationViolation> findByAccountIdOrderByDetectedAtDesc(UUID accountId);

    List<ReconciliationViolation> findByResolvedFalseOrderByDetectedAtDesc();
}
