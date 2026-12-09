package com.buildingcare.service.integrations;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public interface GoogleSheetsClient {

    record SpreadsheetMetadata(String spreadsheetId, String title, List<String> sheetTitles) {}

    record DriveAccessCheck(boolean driveApiAvailable, boolean canEdit, String detail) {}

    boolean isCredentialsConfigured();

    default String getServiceAccountEmail() {
        return null;
    }

    default DriveAccessCheck checkDriveEditorAccess(String spreadsheetId) {
        return new DriveAccessCheck(false, true, "Unchecked");
    }

    SpreadsheetMetadata fetchSpreadsheetMetadata(String spreadsheetId);

    default void invalidateMetadataCache(String spreadsheetId) {}

    void ensureSheetExists(String spreadsheetId, String sheetTitle);

    default void ensureSheetsExistBatch(String spreadsheetId, List<String> sheetTitles) {
        for (String title : sheetTitles) {
            ensureSheetExists(spreadsheetId, title);
        }
    }

    List<List<String>> readSheetValues(String spreadsheetId, String sheetTitle);

    default Map<String, List<List<String>>> readMultipleSheetValues(String spreadsheetId, List<String> sheetTitles) {
        Map<String, List<List<String>>> result = new LinkedHashMap<>();
        for (String title : sheetTitles) {
            result.put(title, readSheetValues(spreadsheetId, title));
        }
        return result;
    }

    void writeSheetValues(String spreadsheetId, String sheetTitle, List<List<Object>> rows);

    void updateRowRange(String spreadsheetId, String rangeA1, List<List<Object>> rows);

    default void updateMultipleRowRanges(String spreadsheetId, Map<String, List<List<Object>>> rangeRows) {
        for (Map.Entry<String, List<List<Object>>> e : rangeRows.entrySet()) {
            updateRowRange(spreadsheetId, e.getKey(), e.getValue());
        }
    }
}
