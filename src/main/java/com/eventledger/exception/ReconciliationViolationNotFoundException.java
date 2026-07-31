package com.eventledger.exception;

import java.util.UUID;

public class ReconciliationViolationNotFoundException extends RuntimeException {

    public ReconciliationViolationNotFoundException(UUID violationId) {
        super("Reconciliation violation not found: " + violationId);
    }
}
