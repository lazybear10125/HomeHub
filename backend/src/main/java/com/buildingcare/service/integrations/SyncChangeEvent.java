package com.buildingcare.service.integrations;

public record SyncChangeEvent(String moduleName, Long entityId, String action) {}
