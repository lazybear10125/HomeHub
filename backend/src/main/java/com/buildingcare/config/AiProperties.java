package com.buildingcare.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {
    private boolean enabled = false;
    private String provider = "gemini";
    private String apiKey = "";
    private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
    private String model = "";
    private String fallbackModel = "";
    private long timeoutMs = 20000L;
    private int maxRetries = 1;
    private int rateLimitMaxRequests = 20;
    private long rateLimitWindowSeconds = 60L;
    private int maxMessageLength = 1000;
    private int maxHistoryMessages = 20;
}
