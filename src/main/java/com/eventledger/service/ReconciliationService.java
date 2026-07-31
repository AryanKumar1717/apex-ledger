package com.eventledger.service;

import com.eventledger.domain.entity.ReconciliationViolation;
import com.eventledger.dto.response.ReconciliationResult;

import java.util.List;
import java.util.UUID;

public interface ReconciliationService {

    ReconciliationResult reconcile(UUID accountId);

    List<ReconciliationResult> reconcileAll();

    List<ReconciliationViolation> getOpenViolations();

    ReconciliationViolation resolveViolation(UUID violationId);
}
