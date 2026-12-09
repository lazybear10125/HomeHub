package com.buildingcare.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.google-sheets")
public class GoogleSheetsProperties {
    private boolean enabled = false;
    private String spreadsheetId = "";
    private String serviceAccountEmail = "";
    private String serviceAccountJson = "";
    private String applicationCredentials = "";
    private int syncIntervalSeconds = 300;
    private int batchSize = 100;
    private int retryLimit = 3;
    private String apiBaseUrl = "https://sheets.googleapis.com/v4/spreadsheets";
    private String oauthTokenUrl = "https://oauth2.googleapis.com/token";
}
