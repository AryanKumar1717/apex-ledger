package com.eventledger.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record ReconciliationResult(
        UUID accountId,
        BigDecimal storedBalance,
        BigDecimal computedBalance,
        boolean matches,
        BigDecimal discrepancy
) {
}
