package com.eventledger.dto.response;

import java.util.List;

public record ReconciliationBatchResponse(
        long totalAccountsChecked,
        long discrepancyCount,
        List<ReconciliationResult> mismatchedAccounts
) {
}
