package com.eventledger.service;

import com.eventledger.dto.request.ProcessManifestRequest;
import com.eventledger.dto.response.ManifestResponse;

public interface ManifestService {

    ManifestResponse processManifest(ProcessManifestRequest request);
}
