package com.ApexLedger.service;

import com.ApexLedger.domain.entity.JournalEntry;
import com.ApexLedger.domain.valueobject.Money;

import java.util.UUID;

public interface PostingService {

    JournalEntry postTransaction(UUID debitAccountId, UUID creditAccountId,
                                  Money amount, String idempotencyKey, String description);
}
