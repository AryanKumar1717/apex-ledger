package com.eventledger.controller;

import com.eventledger.domain.enums.ManifestStage;
import com.eventledger.dto.request.ProcessManifestRequest;
import com.eventledger.dto.response.ManifestResponse;
import com.eventledger.service.ManifestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ManifestController.class)
class ManifestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ManifestService manifestService;

    @Test
    void processManifest_returns201Created() throws Exception {
        UUID manifestId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        ManifestResponse response = new ManifestResponse(manifestId, ManifestStage.SETTLED, true, "Manifest processed successfully");

        when(manifestService.processManifest(any(ProcessManifestRequest.class))).thenReturn(response);

        String jsonBody = """
                {
                    "manifestId": "%s",
                    "sourceAccountId": "%s",
                    "destinationAccountId": "%s",
                    "amount": 100.00,
                    "currency": "USD",
                    "idempotencyKey": "manifest-key-123"
                }
                """.formatted(manifestId, sourceId, destId);

        mockMvc.perform(post("/api/manifests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.manifestId").value(manifestId.toString()))
                .andExpect(jsonPath("$.finalStage").value("SETTLED"))
                .andExpect(jsonPath("$.settled").value(true));
    }
}
