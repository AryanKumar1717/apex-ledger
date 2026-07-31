package com.eventledger.controller;

import com.eventledger.domain.entity.JournalEntry;
import com.eventledger.domain.valueobject.Money;
import com.eventledger.dto.request.PostTransactionRequest;
import com.eventledger.dto.response.TransactionResponse;
import com.eventledger.service.PostingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final PostingService postingService;

    public TransactionController(PostingService postingService) {
        this.postingService = postingService;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> postTransaction(@Valid @RequestBody PostTransactionRequest request) {
        Money amount = Money.of(request.amount(), request.currency());
        JournalEntry entry = postingService.postTransaction(
                request.debitAccountId(),
                request.creditAccountId(),
                amount,
                request.idempotencyKey(),
                request.description()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(entry));
    }

    private TransactionResponse toResponse(JournalEntry entry) {
        return new TransactionResponse(
                entry.getTransactionId(),
                entry.getDebitEvent().getAccountId(),
                entry.getCreditEvent().getAccountId(),
                entry.getDebitEvent().getAmount(),
                entry.getCurrency(),
                entry.getIdempotencyKey(),
                entry.getCreatedAt()
        );
    }
}
