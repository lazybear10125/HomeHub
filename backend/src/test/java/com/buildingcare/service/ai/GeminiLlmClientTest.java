package com.buildingcare.service.ai;

import com.buildingcare.config.AiProperties;
import com.buildingcare.exception.ServiceUnavailableException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GeminiLlmClientTest {

    private AiProperties properties;
    private HttpClient httpClient;
    private GeminiLlmClient client;

    @BeforeEach
    void setUp() {
        properties = new AiProperties();
        properties.setEnabled(true);
        properties.setProvider("gemini");
        properties.setApiKey("test-secret-key-123");
        properties.setBaseUrl("https://generativelanguage.googleapis.com/v1beta");
        properties.setModel("primary-model");
        properties.setFallbackModel("fallback-model");
        properties.setTimeoutMs(5000);
        properties.setMaxRetries(1);

        httpClient = mock(HttpClient.class);
        client = new GeminiLlmClient(properties, new ObjectMapper(), httpClient);
    }

    @Test
    void isConfiguredReflectsEnabledApiKeyAndModel() {
        assertTrue(client.isConfigured());

        properties.setApiKey(" ");
        assertFalse(client.isConfigured());

        properties.setApiKey("test-secret-key-123");
        properties.setModel("");
        assertFalse(client.isConfigured());

        properties.setModel("primary-model");
        properties.setEnabled(false);
        assertFalse(client.isConfigured());
    }

    @Test
    @SuppressWarnings("unchecked")
    void generateStructuredJsonSucceedsWithPrimaryModelAndHeaderKey() throws Exception {
        HttpResponse<String> okResponse = mock(HttpResponse.class);
        when(okResponse.statusCode()).thenReturn(200);
        when(okResponse.body()).thenReturn("""
                {
                  "candidates": [{
                    "content": {
                      "parts": [{ "text": "{\\"assistantMessage\\":\\"Xin chào\\"}" }]
                    }
                  }]
                }
                """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(okResponse);

        String result = client.generateStructuredJson(samplePrompt());

        assertEquals("{\"assistantMessage\":\"Xin chào\"}", result);
        ArgumentCaptor<HttpRequest> reqCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient, times(1)).send(reqCaptor.capture(), any());
        HttpRequest sent = reqCaptor.getValue();
        assertTrue(sent.uri().toString().endsWith("/models/primary-model:generateContent"));
        assertFalse(sent.uri().toString().contains("test-secret-key-123"));
        assertEquals("test-secret-key-123", sent.headers().firstValue("x-goog-api-key").orElse(null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void fallsBackToSecondaryModelOnTransientError() throws Exception {
        HttpResponse<String> rateLimitResp = mock(HttpResponse.class);
        when(rateLimitResp.statusCode()).thenReturn(429);
        when(rateLimitResp.body()).thenReturn("{\"error\":\"rate limited\"}");

        HttpResponse<String> okResp = mock(HttpResponse.class);
        when(okResp.statusCode()).thenReturn(200);
        when(okResp.body()).thenReturn("""
                {
                  "candidates": [{
                    "content": { "parts": [{ "text": "{\\"assistantMessage\\":\\"Fallback OK\\"}" }] }
                  }]
                }
                """);

        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(rateLimitResp)
                .thenReturn(okResp);

        String result = client.generateStructuredJson(samplePrompt());

        assertEquals("{\"assistantMessage\":\"Fallback OK\"}", result);
        ArgumentCaptor<HttpRequest> reqCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient, times(2)).send(reqCaptor.capture(), any());
        List<HttpRequest> calls = reqCaptor.getAllValues();
        assertTrue(calls.get(0).uri().toString().endsWith("/models/primary-model:generateContent"));
        assertTrue(calls.get(1).uri().toString().endsWith("/models/fallback-model:generateContent"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void throwsServiceUnavailableWithoutLeakingKeyWhenBothModelsFailOrTimeout() throws Exception {
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new HttpTimeoutException("timed out"));

        ServiceUnavailableException ex = assertThrows(
                ServiceUnavailableException.class,
                () -> client.generateStructuredJson(samplePrompt())
        );
        assertFalse(ex.getMessage().contains("test-secret-key-123"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void failsImmediatelyOnUnauthorizedApiKeyWithoutRetry() throws Exception {
        for (int statusCode : List.of(400, 401, 403)) {
            reset(httpClient);
            HttpResponse<String> errResp = mock(HttpResponse.class);
            when(errResp.statusCode()).thenReturn(statusCode);
            when(errResp.body()).thenReturn("{\"error\":\"rejected test-secret-key-123\"}");
            when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(errResp);

            ServiceUnavailableException ex = assertThrows(
                    ServiceUnavailableException.class,
                    () -> client.generateStructuredJson(samplePrompt())
            );
            assertFalse(ex.getMessage().contains("test-secret-key-123"));
            verify(httpClient, times(1)).send(any(HttpRequest.class), any());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void fallsBackOn404And5xxAndHandlesIoErrorAndSafetyBlocks() throws Exception {
        HttpResponse<String> notFoundResp = mock(HttpResponse.class);
        when(notFoundResp.statusCode()).thenReturn(404);
        HttpResponse<String> okResp = mock(HttpResponse.class);
        when(okResp.statusCode()).thenReturn(200);
        when(okResp.body()).thenReturn("""
                {"candidates":[{"content":{"parts":[{"text":"{\\"assistantMessage\\":\\"OK\\"}"}]}}]}
                """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(notFoundResp)
                .thenReturn(okResp);

        assertEquals("{\"assistantMessage\":\"OK\"}", client.generateStructuredJson(samplePrompt()));

        reset(httpClient);
        HttpResponse<String> blockedResp = mock(HttpResponse.class);
        when(blockedResp.statusCode()).thenReturn(200);
        when(blockedResp.body()).thenReturn("""
                {"promptFeedback":{"blockReason":"SAFETY"}}
                """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(blockedResp);
        assertThrows(ServiceUnavailableException.class, () -> client.generateStructuredJson(samplePrompt()));

        reset(httpClient);
        HttpResponse<String> finishSafetyResp = mock(HttpResponse.class);
        when(finishSafetyResp.statusCode()).thenReturn(200);
        when(finishSafetyResp.body()).thenReturn("""
                {"candidates":[{"finishReason":"SAFETY","content":{"parts":[{"text":"partial"}]}}]}
                """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(finishSafetyResp);
        assertThrows(ServiceUnavailableException.class, () -> client.generateStructuredJson(samplePrompt()));

        reset(httpClient);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new java.io.IOException("Connection reset"));
        assertThrows(ServiceUnavailableException.class, () -> client.generateStructuredJson(samplePrompt()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void returnsClearMessagesForMissingKeyInvalidKeyAndQuota429WithoutLeakingKey() throws Exception {
        properties.setApiKey("");
        ServiceUnavailableException missingEx = assertThrows(
                ServiceUnavailableException.class,
                () -> client.generateStructuredJson(samplePrompt())
        );
        assertTrue(missingEx.getMessage().contains("GEMINI_API_KEY"));

        properties.setApiKey("real-secret-gemini-key-xyz");
        HttpResponse<String> unauthorizedResp = mock(HttpResponse.class);
        when(unauthorizedResp.statusCode()).thenReturn(401);
        when(unauthorizedResp.body()).thenReturn("{\"error\":\"API key not valid\"}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(unauthorizedResp);
        ServiceUnavailableException invalidEx = assertThrows(
                ServiceUnavailableException.class,
                () -> client.generateStructuredJson(samplePrompt())
        );
        assertTrue(invalidEx.getMessage().contains("không hợp lệ"));
        assertFalse(invalidEx.getMessage().contains("real-secret-gemini-key-xyz"));

        HttpResponse<String> quotaResp = mock(HttpResponse.class);
        when(quotaResp.statusCode()).thenReturn(429);
        when(quotaResp.body()).thenReturn("{\"error\":\"Resource exhausted\"}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(quotaResp);
        ServiceUnavailableException quotaEx = assertThrows(
                ServiceUnavailableException.class,
                () -> client.generateStructuredJson(samplePrompt())
        );
        assertTrue(quotaEx.getMessage().contains("quota"));
        assertFalse(quotaEx.getMessage().contains("real-secret-gemini-key-xyz"));
        HttpResponse<String> badReqResp = mock(HttpResponse.class);
        when(badReqResp.statusCode()).thenReturn(400);
        when(badReqResp.body()).thenReturn("{\"error\":{\"message\":\"Invalid JSON schema\"}}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(badReqResp);
        ServiceUnavailableException badReqEx = assertThrows(
                ServiceUnavailableException.class,
                () -> client.generateStructuredJson(samplePrompt())
        );
        assertTrue(badReqEx.getMessage().contains("không hợp lệ"));
        assertFalse(badReqEx.getMessage().contains("real-secret-gemini-key-xyz"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void verifyConnectionNeverLeaksKeyAndHandlesMissingAndValidKey() throws Exception {
        properties.setApiKey("");
        LlmProviderClient.ConnectionCheckResult missing = client.verifyConnection();
        assertFalse(missing.configured());
        assertFalse(missing.connected());
        assertTrue(missing.message().contains("GEMINI_API_KEY"));

        properties.setApiKey("real-secret-gemini-key-xyz");
        HttpResponse<String> okResp = mock(HttpResponse.class);
        when(okResp.statusCode()).thenReturn(200);
        when(okResp.body()).thenReturn("""
                {"candidates":[{"content":{"parts":[{"text":"{\\"ok\\":true}"}]}}]}
                """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(okResp);

        LlmProviderClient.ConnectionCheckResult ok = client.verifyConnection();
        assertTrue(ok.configured());
        assertTrue(ok.connected());
        assertFalse(ok.message().contains("real-secret-gemini-key-xyz"));
    }

    private LlmProviderClient.LlmPrompt samplePrompt() {
        return new LlmProviderClient.LlmPrompt(
                "System",
                List.of(new LlmProviderClient.LlmTurn("user", "Đèn hành lang hỏng")),
                Map.of("type", "OBJECT")
        );
    }
}
