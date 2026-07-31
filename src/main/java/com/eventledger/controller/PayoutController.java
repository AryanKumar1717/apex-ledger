package com.eventledger.controller;

import com.eventledger.domain.entity.Payout;
import com.eventledger.dto.request.CreatePayoutRequest;
import com.eventledger.dto.request.TransitionPayoutRequest;
import com.eventledger.dto.response.PayoutResponse;
import com.eventledger.service.PayoutService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/payouts")
public class PayoutController {

    private final PayoutService payoutService;

    public PayoutController(PayoutService payoutService) {
        this.payoutService = payoutService;
    }

    @PostMapping
    public ResponseEntity<PayoutResponse> createPayout(@Valid @RequestBody CreatePayoutRequest request) {
        Payout payout = payoutService.createPayout(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(payout));
    }

    @PostMapping("/{payoutId}/transitions")
    public ResponseEntity<PayoutResponse> transitionPayout(
            @PathVariable UUID payoutId,
            @Valid @RequestBody TransitionPayoutRequest request) {
        Payout payout = payoutService.transitionPayout(payoutId, request);
        return ResponseEntity.ok(toResponse(payout));
    }

    @GetMapping("/{payoutId}")
    public ResponseEntity<PayoutResponse> getPayout(@PathVariable UUID payoutId) {
        Payout payout = payoutService.getPayout(payoutId);
        return ResponseEntity.ok(toResponse(payout));
    }

    private PayoutResponse toResponse(Payout payout) {
        return new PayoutResponse(
                payout.getPayoutId(),
                payout.getAccountId(),
                payout.getAmount(),
                payout.getCurrency(),
                payout.getStatus(),
                payout.getIdempotencyKey(),
                payout.getFailureCode(),
                payout.getFailureReason(),
                payout.getCreatedAt(),
                payout.getUpdatedAt(),
                payout.getProcessingStartedAt(),
                payout.getSentAt(),
                payout.getConfirmedAt(),
                payout.getFailedAt()
        );
    }
}
