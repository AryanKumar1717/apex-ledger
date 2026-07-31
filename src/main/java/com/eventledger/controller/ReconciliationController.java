package com.eventledger.controller;

import com.eventledger.domain.entity.ReconciliationViolation;
import com.eventledger.dto.response.ReconciliationBatchResponse;
import com.eventledger.dto.response.ReconciliationResult;
import com.eventledger.service.ReconciliationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<ReconciliationResult> reconcileAccount(@PathVariable UUID accountId) {
        ReconciliationResult result = reconciliationService.reconcile(accountId);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/accounts")
    public ResponseEntity<ReconciliationBatchResponse> reconcileAllAccounts() {
        List<ReconciliationResult> allResults = reconciliationService.reconcileAll();
        List<ReconciliationResult> mismatched = allResults.stream()
                .filter(r -> !r.matches())
                .toList();

        ReconciliationBatchResponse response = new ReconciliationBatchResponse(
                allResults.size(),
                mismatched.size(),
                mismatched
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/violations")
    public ResponseEntity<List<ReconciliationViolation>> getOpenViolations() {
        List<ReconciliationViolation> violations = reconciliationService.getOpenViolations();
        return ResponseEntity.ok(violations);
    }

    @PostMapping("/violations/{violationId}/resolve")
    public ResponseEntity<ReconciliationViolation> resolveViolation(@PathVariable UUID violationId) {
        ReconciliationViolation resolved = reconciliationService.resolveViolation(violationId);
        return ResponseEntity.ok(resolved);
    }
}
