package com.buildingcare.common;

/**
 * Shared text normalization helpers for AI response parsing and string sanitization.
 */
public final class TextNormalizeUtils {

    private TextNormalizeUtils() {
    }

    /**
     * Strips surrounding markdown code fences (e.g. ```json ... ```) from raw text.
     */
    public static String stripCodeFence(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
            trimmed = trimmed.trim();
        }
        return trimmed;
    }

    /**
     * Strips markdown code fences and extracts the outermost JSON object if extra prose surrounds it.
     */
    public static String stripJsonCodeFence(String raw) {
        if (raw == null) {
            return "{}";
        }
        String cleaned = stripCodeFence(raw);
        if (!cleaned.startsWith("{")) {
            int firstBrace = cleaned.indexOf('{');
            int lastBrace = cleaned.lastIndexOf('}');
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                cleaned = cleaned.substring(firstBrace, lastBrace + 1).trim();
            }
        }
        return cleaned;
    }

    public static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
}
