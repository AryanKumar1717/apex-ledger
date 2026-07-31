package com.eventledger.controller;

import com.eventledger.dto.request.ProcessManifestRequest;
import com.eventledger.dto.response.ManifestResponse;
import com.eventledger.service.ManifestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/manifests")
public class ManifestController {

    private final ManifestService manifestService;

    public ManifestController(ManifestService manifestService) {
        this.manifestService = manifestService;
    }

    @PostMapping
    public ResponseEntity<ManifestResponse> processManifest(@Valid @RequestBody ProcessManifestRequest request) {
        ManifestResponse response = manifestService.processManifest(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
