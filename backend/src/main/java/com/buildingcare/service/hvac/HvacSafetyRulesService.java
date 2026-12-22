package com.buildingcare.service.hvac;

import com.buildingcare.entity.HvacConfiguration;
import com.buildingcare.entity.enums.HvacLevel;
import com.buildingcare.entity.enums.HvacOperatingMode;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class HvacSafetyRulesService {

    public record SafetyValidationResult(
            boolean valid,
            String reason,
            HvacOperatingMode safeMode,
            BigDecimal safeTargetTemperature,
            HvacLevel safeFanLevel,
            HvacLevel safeVentilationLevel
    ) {
        public static SafetyValidationResult ok(HvacOperatingMode mode, BigDecimal targetTemp,
                                                HvacLevel fanLevel, HvacLevel ventilationLevel) {
            return new SafetyValidationResult(true, "Hợp lệ theo Safety Rules", mode, targetTemp, fanLevel, ventilationLevel);
        }

        public static SafetyValidationResult rejected(String reason, HvacConfiguration current) {
            return new SafetyValidationResult(false, reason,
                    current.getOperatingMode(), current.getTargetTemperature(),
                    current.getFanLevel(), current.getVentilationLevel());
        }
    }

    public SafetyValidationResult validateDecision(
            HvacOperatingMode proposedMode,
            BigDecimal proposedTargetTemp,
            HvacLevel proposedFanLevel,
            HvacLevel proposedVentilationLevel,
            BigDecimal estimatedEnergy,
            LocalTime currentSimTime,
            HvacConfiguration rules) {

        if (proposedMode == null || proposedTargetTemp == null
                || proposedFanLevel == null || proposedVentilationLevel == null) {
            return SafetyValidationResult.rejected("Thiếu thông số vận hành bắt buộc từ đề xuất", rules);
        }

        BigDecimal minTemp = rules.getMinTargetTemp() != null ? rules.getMinTargetTemp() : new BigDecimal("20.00");
        BigDecimal maxTemp = rules.getMaxTargetTemp() != null ? rules.getMaxTargetTemp() : new BigDecimal("28.00");
        if (proposedTargetTemp.compareTo(minTemp) < 0 || proposedTargetTemp.compareTo(maxTemp) > 0) {
            return SafetyValidationResult.rejected(
                    String.format("Nhiệt độ mục tiêu %s°C nằm ngoài giới hạn an toàn (%s°C – %s°C)",
                            proposedTargetTemp, minTemp, maxTemp),
                    rules);
        }

        Set<String> allowedModes = parseAllowedModes(rules.getAllowedOperatingModes());
        if (!allowedModes.isEmpty() && !allowedModes.contains(proposedMode.name())) {
            return SafetyValidationResult.rejected(
                    "Chế độ vận hành " + proposedMode.name() + " không nằm trong danh sách được phép (" + rules.getAllowedOperatingModes() + ")",
                    rules);
        }

        if (exceedsMaxFanLevel(proposedFanLevel, rules.getMaxFanLevel())) {
            return SafetyValidationResult.rejected(
                    "Mức quạt " + proposedFanLevel + " vượt quá giới hạn cho phép (" + rules.getMaxFanLevel() + ")",
                    rules);
        }

        if (estimatedEnergy != null && rules.getMaxEnergyConsumption() != null
                && estimatedEnergy.compareTo(rules.getMaxEnergyConsumption()) > 0) {
            return SafetyValidationResult.rejected(
                    String.format("Công suất tiêu thụ dự kiến %s kWh vượt ngưỡng tối đa %s kWh",
                            estimatedEnergy, rules.getMaxEnergyConsumption()),
                    rules);
        }

        if (currentSimTime != null && proposedMode != HvacOperatingMode.OFF) {
            LocalTime start = parseTimeOrDefault(rules.getAllowedStartHour(), LocalTime.of(6, 0));
            LocalTime end = parseTimeOrDefault(rules.getAllowedEndHour(), LocalTime.of(23, 0));
            if (currentSimTime.isBefore(start) || currentSimTime.isAfter(end)) {
                return SafetyValidationResult.rejected(
                        String.format("Giờ vận hành %s nằm ngoài khung giờ cho phép (%s – %s)",
                                currentSimTime.toString().substring(0, 5), start, end),
                        rules);
            }
        }

        return SafetyValidationResult.ok(proposedMode, proposedTargetTemp, proposedFanLevel, proposedVentilationLevel);
    }

    public boolean isValidSafetyBounds(BigDecimal minTemp, BigDecimal maxTemp, String startHour, String endHour) {
        if (minTemp == null || maxTemp == null) {
            return false;
        }
        if (minTemp.compareTo(new BigDecimal("16.00")) < 0 || maxTemp.compareTo(new BigDecimal("32.00")) > 0) {
            return false;
        }
        if (minTemp.compareTo(maxTemp) >= 0) {
            return false;
        }
        LocalTime start = parseTimeOrDefault(startHour, null);
        LocalTime end = parseTimeOrDefault(endHour, null);
        return start == null || end == null || !start.isAfter(end);
    }

    private Set<String> parseAllowedModes(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    private boolean exceedsMaxFanLevel(HvacLevel proposed, HvacLevel maxAllowed) {
        if (maxAllowed == null || maxAllowed == HvacLevel.AUTO || proposed == HvacLevel.AUTO) {
            return false;
        }
        return levelRank(proposed) > levelRank(maxAllowed);
    }

    private int levelRank(HvacLevel level) {
        return switch (level) {
            case LOW -> 1;
            case MEDIUM -> 2;
            case HIGH -> 3;
            case AUTO -> 2;
        };
    }

    private LocalTime parseTimeOrDefault(String hhmm, LocalTime fallback) {
        if (hhmm == null || hhmm.isBlank()) {
            return fallback;
        }
        try {
            return LocalTime.parse(hhmm.trim());
        } catch (Exception ex) {
            return fallback;
        }
    }
}
