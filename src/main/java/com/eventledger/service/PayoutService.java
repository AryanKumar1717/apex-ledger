package com.eventledger.service;

import com.eventledger.domain.entity.Payout;
import com.eventledger.dto.request.CreatePayoutRequest;
import com.eventledger.dto.request.TransitionPayoutRequest;

import java.util.UUID;

public interface PayoutService {

    Payout createPayout(CreatePayoutRequest request);

    Payout transitionPayout(UUID payoutId, TransitionPayoutRequest request);

    Payout getPayout(UUID payoutId);
}
