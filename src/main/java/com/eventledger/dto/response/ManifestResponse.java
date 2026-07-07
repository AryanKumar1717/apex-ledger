package com.ApexLedger.dto.response;

import com.ApexLedger.domain.enums.ManifestStage;

import java.util.UUID;

public record ManifestResponse(
        UUID manifestId,
        ManifestStage finalStage,
        boolean settled,
        String message
) {
}
