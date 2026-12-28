package com.buildingcare.service.hvac;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.service.ai.LlmProviderClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class HvacAiService {

    private final LlmProviderClient llmProviderClient;
    private final HvacSimulationService simulationService;
    private final HvacSafetyRulesService safetyRulesService;
    private final HvacSimulationRepository simulationRepository;
    private final HvacConfigurationRepository configurationRepository;
    private final HvacSensorDataRepository sensorDataRepository;
    private final HvacEquipmentRepository equipmentRepository;
    private final HvacAiRecommendationRepository recommendationRepository;
    private final HvacOperationHistoryRepository operationHistoryRepository;
    private final ObjectMapper objectMapper;

    private final AtomicBoolean aiExecutionLock = new AtomicBoolean(false);

    @Transactional
    public HvacDtos.AiAnalyzeResponse analyzeCurrentEnvironment() {
        HvacSimulation sim = simulationService.getOrCreateSimulation();
        HvacConfiguration cfg = simulationService.getOrCreateConfiguration(sim);
        HvacSensorData latest = sensorDataRepository
                .findTopBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId())
                .orElse(null);
        if (latest == null) {
            simulationService.getCurrentState();
            latest = sensorDataRepository
                    .findTopBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId())
                    .orElseThrow();
        }

        boolean hot = latest.getTemperature().compareTo(cfg.getTargetTemperature().add(new BigDecimal("1.20"))) > 0;
        boolean cold = latest.getTemperature().compareTo(cfg.getTargetTemperature().subtract(new BigDecimal("1.50"))) < 0;
        boolean highHum = latest.getHumidity().compareTo(cfg.getMaxHumidity()) > 0;
        boolean poorAir = latest.getCo2() > cfg.getMaxCo2();
        boolean highOcc = latest.getOccupancy() >= 180;
        boolean energyIneff = latest.getEnergyConsumption().compareTo(cfg.getMaxEnergyConsumption().multiply(new BigDecimal("0.80"))) > 0;
        long faultOrWarn = equipmentRepository.countByOperatingStatusAndDeletedAtIsNull(HvacOperatingStatus.FAULT)
                + equipmentRepository.countByOperatingStatusAndDeletedAtIsNull(HvacOperatingStatus.WARNING);
        boolean anomaly = hot || highHum || poorAir || energyIneff || faultOrWarn > 0;

        List<String> findings = new ArrayList<>();
        if (hot) findings.add("Nhiệt độ khu vực Shopping Area (" + latest.getTemperature() + "°C) cao hơn mục tiêu (" + cfg.getTargetTemperature() + "°C).");
        if (cold) findings.add("Nhiệt độ phòng (" + latest.getTemperature() + "°C) thấp hơn mục tiêu, có thể tăng nhẹ nhiệt độ để tiết kiệm điện.");
        if (highHum) findings.add("Độ ẩm cao (" + latest.getHumidity() + "% > " + cfg.getMaxHumidity() + "%).");
        if (poorAir) findings.add("CO2 cao (" + latest.getCo2() + " ppm > " + cfg.getMaxCo2() + " ppm), cần tăng thông gió.");
        if (highOcc) findings.add("Mật độ khách tại tầng 3 cao (" + latest.getOccupancy() + " người), tải nhiệt tăng.");
        if (energyIneff) findings.add("Công suất tiêu thụ điện cao (" + latest.getEnergyConsumption() + " kWh).");
        if (faultOrWarn > 0) findings.add("Có " + faultOrWarn + " thiết bị HVAC đang ở trạng thái cảnh báo hoặc lỗi mô phỏng.");
        if (findings.isEmpty()) findings.add("Các thông số môi trường và tiêu thụ năng lượng đang ổn định.");

        String suggestedAction = poorAir
                ? "Tăng mức thông gió lên HIGH và duy trì làm mát ổn định."
                : hot ? "Đặt chế độ COOLING với nhiệt độ mục tiêu 23.5–24°C và quạt MEDIUM/HIGH."
                : cold ? "Nâng nhiệt độ mục tiêu lên 25°C hoặc chuyển FAN_ONLY để giảm tiêu thụ điện."
                : "Duy trì vận hành tối ưu hiện tại.";

        return HvacDtos.AiAnalyzeResponse.builder()
                .comfortHot(hot)
                .comfortCold(cold)
                .highHumidity(highHum)
                .poorAirQuality(poorAir)
                .highOccupancyImpact(highOcc)
                .energyInefficient(energyIneff)
                .anomalyDetected(anomaly)
                .summary(String.join(" ", findings))
                .findings(findings)
                .suggestedAction(suggestedAction)
                .sourceEngine(llmProviderClient.isConfigured() ? "GEMINI_READY" : "RULE_BASED")
                .aiDegraded(sim.isAiDegraded())
                .build();
    }

    @Transactional
    public HvacDtos.AiRecommendationResponse generateRecommendation(boolean autoApplyIfAutomatic) {
        if (!aiExecutionLock.compareAndSet(false, true)) {
            throw new BusinessException("Hệ thống AI đang xử lý phân tích, vui lòng đợi giây lát");
        }
        try {
            HvacSimulation sim = simulationService.getOrCreateSimulation();
            HvacConfiguration cfg = simulationService.getOrCreateConfiguration(sim);
            HvacSensorData latest = sensorDataRepository
                    .findTopBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId())
                    .orElse(null);
            if (latest == null) {
                simulationService.getCurrentState();
                latest = sensorDataRepository
                        .findTopBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId())
                        .orElseThrow();
            }

            List<HvacSensorData> recentHistory = sensorDataRepository
                    .findBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId(), PageRequest.of(0, 6));
            List<HvacEquipment> equipments = equipmentRepository.findAllByDeletedAtIsNullOrderByEquipmentCodeAsc();

            Map<String, Object> inputSnapshot = buildInputSnapshot(sim, cfg, latest, recentHistory, equipments);
            String snapshotJson = writeJsonSafe(inputSnapshot);

            ParsedAiDecision decision;
            String sourceEngine = "GEMINI";
            boolean degraded = false;
            String degradedReason = null;

            if (llmProviderClient.isConfigured()) {
                try {
                    String rawJson = llmProviderClient.generateStructuredJson(buildPrompt(snapshotJson));
                    decision = parseAndValidateAiJson(rawJson);
                } catch (Exception ex) {
                    log.warn("Gemini HVAC optimization failed, falling back to rule-based engine: {}", ex.getMessage());
                    degraded = true;
                    degradedReason = "Gemini tạm gián đoạn — sử dụng Rule-based Fallback";
                    sourceEngine = "RULE_FALLBACK";
                    decision = computeRuleBasedDecision(sim, cfg, latest);
                }
            } else {
                sourceEngine = "RULE_FALLBACK";
                degraded = false;
                decision = computeRuleBasedDecision(sim, cfg, latest);
            }

            sim.setAiDegraded(degraded);
            sim.setAiStatusMessage(degradedReason);
            sim.setLastAiDecisionAt(LocalDateTime.now());
            simulationRepository.save(sim);

            // Validate against Safety Rules
            var safety = safetyRulesService.validateDecision(
                    decision.mode(),
                    decision.targetTemperature(),
                    decision.fanLevel(),
                    decision.ventilationLevel(),
                    decision.estimatedEnergyConsumption(),
                    sim.getCurrentTime().toLocalTime(),
                    cfg);

            HvacRecommendationStatus initialStatus = safety.valid()
                    ? HvacRecommendationStatus.PENDING
                    : HvacRecommendationStatus.INVALID;

            HvacAiRecommendation rec = HvacAiRecommendation.builder()
                    .simulation(sim)
                    .recommendationType("OPTIMIZATION")
                    .sourceEngine(sourceEngine)
                    .inputSnapshot(snapshotJson)
                    .proposedConfiguration(writeJsonSafe(decision))
                    .recommendedMode(decision.mode())
                    .targetTemperature(decision.targetTemperature())
                    .fanLevel(decision.fanLevel())
                    .ventilationLevel(decision.ventilationLevel())
                    .estimatedEnergyConsumption(decision.estimatedEnergyConsumption())
                    .optimizationObjective(decision.optimizationObjective())
                    .explanation(decision.explanation())
                    .confidence(decision.confidence())
                    .status(initialStatus)
                    .safetyNote(safety.reason())
                    .build();
            rec = recommendationRepository.save(rec);

            if (!safety.valid()) {
                simulationService.recordOperation(sim, cfg, "SAFETY_GUARD",
                        "Từ chối đề xuất AI (" + sourceEngine + "): " + safety.reason());
                return toRecommendationDto(rec);
            }

            if (autoApplyIfAutomatic && cfg.getControlMode() == HvacControlMode.AI_AUTOMATIC) {
                applyRecommendationInternal(sim, cfg, rec, "AI_AUTOMATIC");
            }
            return toRecommendationDto(rec);
        } finally {
            aiExecutionLock.set(false);
        }
    }

    @Transactional
    public HvacDtos.AiRecommendationResponse applyRecommendation(Long recommendationId) {
        HvacSimulation sim = simulationService.getOrCreateSimulation();
        HvacConfiguration cfg = simulationService.getOrCreateConfiguration(sim);
        HvacAiRecommendation rec = recommendationId != null
                ? recommendationRepository.findById(recommendationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đề xuất AI"))
                : recommendationRepository.findTopBySimulationIdOrderByCreatedAtDesc(sim.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Chưa có đề xuất AI nào để áp dụng"));

        if (rec.getStatus() == HvacRecommendationStatus.INVALID) {
            throw new BusinessException("Không thể áp dụng đề xuất vi phạm Safety Rules: " + rec.getSafetyNote());
        }
        if (rec.getStatus() != HvacRecommendationStatus.PENDING) {
            throw new BusinessException("Chỉ có thể áp dụng đề xuất AI đang ở trạng thái chờ (PENDING)");
        }
        var safety = safetyRulesService.validateDecision(
                rec.getRecommendedMode(),
                rec.getTargetTemperature(),
                rec.getFanLevel(),
                rec.getVentilationLevel(),
                rec.getEstimatedEnergyConsumption(),
                sim.getCurrentTime().toLocalTime(),
                cfg);
        if (!safety.valid()) {
            rec.setStatus(HvacRecommendationStatus.INVALID);
            rec.setSafetyNote(safety.reason());
            recommendationRepository.save(rec);
            throw new BusinessException("Đề xuất không vượt qua kiểm tra Safety Rules: " + safety.reason());
        }

        applyRecommendationInternal(sim, cfg, rec,
                cfg.getControlMode() == HvacControlMode.AI_AUTOMATIC ? "AI_AUTOMATIC" : "AI_ASSISTED");
        return toRecommendationDto(rec);
    }

    @Transactional
    public void runAutomaticOptimizationIfDue() {
        HvacSimulation sim = simulationService.getOrCreateSimulation();
        if (sim.getSimulationStatus() != HvacSimulationStatus.RUNNING) {
            return;
        }
        HvacConfiguration cfg = simulationService.getOrCreateConfiguration(sim);
        if (cfg.getControlMode() != HvacControlMode.AI_AUTOMATIC) {
            return;
        }
        int intervalSec = cfg.getAiDecisionIntervalSeconds() != null ? cfg.getAiDecisionIntervalSeconds() : 30;
        if (sim.getLastAiDecisionAt() != null
                && Duration.between(sim.getLastAiDecisionAt(), LocalDateTime.now()).getSeconds() < intervalSec) {
            return;
        }
        generateRecommendation(true);
    }

    @Transactional(readOnly = true)
    public PageResponse<HvacDtos.AiRecommendationResponse> listRecommendations(Pageable pageable) {
        HvacSimulation sim = simulationService.getOrCreateSimulation();
        return PageResponse.from(
                recommendationRepository.findBySimulationIdOrderByCreatedAtDesc(sim.getId(), pageable),
                HvacAiService::toRecommendationDto);
    }

    @Transactional(readOnly = true)
    public PageResponse<HvacDtos.OperationHistoryResponse> listOperationHistory(Pageable pageable) {
        HvacSimulation sim = simulationService.getOrCreateSimulation();
        return PageResponse.from(
                operationHistoryRepository.findBySimulationIdOrderByCreatedAtDesc(sim.getId(), pageable),
                HvacAiService::toOperationHistoryDto);
    }

    /**
     * Validates raw AI JSON output strictly; throws BusinessException if malformed or out of schema.
     */
    public ParsedAiDecision parseAndValidateAiJson(String rawJson) {
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            String modeStr = root.path("recommendedMode").asText("").trim().toUpperCase(Locale.ROOT);
            HvacOperatingMode mode = HvacOperatingMode.valueOf(modeStr);

            if (!root.has("targetTemperature") || !root.get("targetTemperature").isNumber()) {
                throw new BusinessException("AI output thiếu hoặc sai định dạng targetTemperature");
            }
            BigDecimal targetTemp = root.get("targetTemperature").decimalValue().setScale(2, RoundingMode.HALF_UP);

            HvacLevel fanLevel = HvacLevel.valueOf(root.path("fanLevel").asText("").trim().toUpperCase(Locale.ROOT));
            HvacLevel ventLevel = HvacLevel.valueOf(root.path("ventilationLevel").asText("").trim().toUpperCase(Locale.ROOT));

            BigDecimal estEnergy = root.has("estimatedEnergyConsumption") && root.get("estimatedEnergyConsumption").isNumber()
                    ? root.get("estimatedEnergyConsumption").decimalValue().setScale(2, RoundingMode.HALF_UP)
                    : new BigDecimal("95.00");

            String explanation = root.path("explanation").asText("").trim();
            if (explanation.isEmpty()) {
                throw new BusinessException("AI output thiếu giải thích (explanation)");
            }
            String objective = root.path("optimizationObjective").asText("BALANCE_COMFORT_AND_ENERGY").trim();
            BigDecimal confidence = root.has("confidence") && root.get("confidence").isNumber()
                    ? root.get("confidence").decimalValue().setScale(2, RoundingMode.HALF_UP)
                    : new BigDecimal("0.80");
            if (confidence.compareTo(BigDecimal.ZERO) < 0 || confidence.compareTo(BigDecimal.ONE) > 0) {
                confidence = new BigDecimal("0.80");
            }

            return new ParsedAiDecision(mode, targetTemp, fanLevel, ventLevel, estEnergy, explanation, objective, confidence);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException("AI trả về JSON không hợp lệ: " + ex.getMessage());
        }
    }

    private void applyRecommendationInternal(
            HvacSimulation sim,
            HvacConfiguration cfg,
            HvacAiRecommendation rec,
            String source) {
        cfg.setOperatingMode(rec.getRecommendedMode());
        cfg.setTargetTemperature(rec.getTargetTemperature());
        cfg.setFanLevel(rec.getFanLevel());
        cfg.setVentilationLevel(rec.getVentilationLevel());
        configurationRepository.save(cfg);

        rec.setStatus(HvacRecommendationStatus.APPLIED);
        rec.setAppliedAt(LocalDateTime.now());
        recommendationRepository.save(rec);

        simulationService.recordOperation(sim, cfg, source,
                String.format("[%s] %s (%s°C, Quạt %s, Thông gió %s) — %s",
                        rec.getSourceEngine(), rec.getRecommendedMode(), rec.getTargetTemperature(),
                        rec.getFanLevel(), rec.getVentilationLevel(), rec.getExplanation()));
    }

    private ParsedAiDecision computeRuleBasedDecision(
            HvacSimulation sim,
            HvacConfiguration cfg,
            HvacSensorData latest) {
        double temp = latest.getTemperature().doubleValue();
        double hum = latest.getHumidity().doubleValue();
        int co2 = latest.getCo2();
        int occ = latest.getOccupancy();

        HvacOperatingMode mode = HvacOperatingMode.COOLING;
        double targetTemp = 24.5;
        HvacLevel fan = HvacLevel.MEDIUM;
        HvacLevel vent = HvacLevel.MEDIUM;
        String objective = "BALANCE_COMFORT_AND_ENERGY";
        List<String> reasons = new ArrayList<>();

        if (temp > 26.5 || occ > 180) {
            targetTemp = 23.5;
            fan = HvacLevel.HIGH;
            reasons.add("Nhiệt độ hoặc mật độ khách cao tại Shopping Area");
        } else if (temp < 22.0 && occ < 60) {
            mode = HvacOperatingMode.FAN_ONLY;
            targetTemp = 25.5;
            fan = HvacLevel.LOW;
            objective = "ENERGY_SAVING";
            reasons.add("Nhiệt độ đã mát và mật độ thấp, giảm tải máy nén để tiết kiệm điện");
        } else {
            targetTemp = 24.5;
            reasons.add("Duy trì vùng thoải mái tối ưu năng lượng");
        }

        if (co2 > cfg.getMaxCo2() - 100 || sim.getScenario() == HvacScenario.POOR_AIR_QUALITY) {
            vent = HvacLevel.HIGH;
            reasons.add("Tăng thông gió cấp gió tươi giảm CO2 (" + co2 + " ppm)");
        }
        if (hum > cfg.getMaxHumidity().doubleValue()) {
            mode = HvacOperatingMode.COOLING;
            targetTemp = Math.min(targetTemp, 24.0);
            reasons.add("Kiểm soát độ ẩm cao (" + hum + "%)");
        }

        BigDecimal clampedTemp = BigDecimal.valueOf(targetTemp)
                .max(cfg.getMinTargetTemp())
                .min(cfg.getMaxTargetTemp())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal estEnergy = latest.getEnergyConsumption()
                .multiply(mode == HvacOperatingMode.FAN_ONLY ? new BigDecimal("0.45") : new BigDecimal("0.92"))
                .setScale(2, RoundingMode.HALF_UP);

        return new ParsedAiDecision(
                mode,
                clampedTemp,
                fan,
                vent,
                estEnergy,
                String.join(". ", reasons) + ".",
                objective,
                new BigDecimal("0.84"));
    }

    private Map<String, Object> buildInputSnapshot(
            HvacSimulation sim,
            HvacConfiguration cfg,
            HvacSensorData latest,
            List<HvacSensorData> history,
            List<HvacEquipment> equipments) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("scenario", sim.getScenario().name());
        snap.put("simulatedTime", sim.getCurrentTime().toString());
        snap.put("environment", Map.of(
                "temperature", latest.getTemperature(),
                "humidity", latest.getHumidity(),
                "co2", latest.getCo2(),
                "occupancy", latest.getOccupancy(),
                "outdoorTemperature", latest.getOutdoorTemperature(),
                "outdoorHumidity", latest.getOutdoorHumidity(),
                "energyConsumption", latest.getEnergyConsumption()
        ));
        snap.put("currentConfig", Map.of(
                "operatingMode", cfg.getOperatingMode().name(),
                "targetTemperature", cfg.getTargetTemperature(),
                "fanLevel", cfg.getFanLevel().name(),
                "ventilationLevel", cfg.getVentilationLevel().name(),
                "minTargetTemp", cfg.getMinTargetTemp(),
                "maxTargetTemp", cfg.getMaxTargetTemp()
        ));
        snap.put("equipmentSummary", equipments.stream()
                .map(e -> Map.of("code", e.getEquipmentCode(), "type", e.getEquipmentType().name(), "status", e.getOperatingStatus().name()))
                .toList());
        snap.put("recentTemps", history.stream().map(HvacSensorData::getTemperature).toList());
        return snap;
    }

    private LlmProviderClient.LlmPrompt buildPrompt(String snapshotJson) {
        String systemInstruction = """
                Bạn là chuyên gia AI tối ưu vận hành hệ thống HVAC mô phỏng cho tầng 3 (Shopping Area) của Trung tâm thương mại HomeHub.
                Chỉ trả về JSON hợp lệ theo schema, không thêm markdown.
                Các giá trị phải an toàn, hợp lý (targetTemperature trong khoảng cho phép trong currentConfig).
                Giải thích ngắn gọn bằng tiếng Việt.
                """;
        Map<String, Object> schema = Map.of(
                "type", "OBJECT",
                "properties", Map.of(
                        "recommendedMode", Map.of("type", "STRING", "enum", List.of("COOLING", "HEATING", "AUTO", "FAN_ONLY", "OFF")),
                        "targetTemperature", Map.of("type", "NUMBER"),
                        "fanLevel", Map.of("type", "STRING", "enum", List.of("LOW", "MEDIUM", "HIGH", "AUTO")),
                        "ventilationLevel", Map.of("type", "STRING", "enum", List.of("LOW", "MEDIUM", "HIGH", "AUTO")),
                        "estimatedEnergyConsumption", Map.of("type", "NUMBER"),
                        "explanation", Map.of("type", "STRING"),
                        "optimizationObjective", Map.of("type", "STRING"),
                        "confidence", Map.of("type", "NUMBER")
                ),
                "required", List.of("recommendedMode", "targetTemperature", "fanLevel", "ventilationLevel", "explanation", "confidence")
        );
        return new LlmProviderClient.LlmPrompt(
                systemInstruction,
                List.of(new LlmProviderClient.LlmTurn("user", "Dữ liệu mô phỏng HVAC hiện tại:\n" + snapshotJson)),
                schema);
    }

    private String writeJsonSafe(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }

    public record ParsedAiDecision(
            HvacOperatingMode mode,
            BigDecimal targetTemperature,
            HvacLevel fanLevel,
            HvacLevel ventilationLevel,
            BigDecimal estimatedEnergyConsumption,
            String explanation,
            String optimizationObjective,
            BigDecimal confidence
    ) {}

    public static HvacDtos.AiRecommendationResponse toRecommendationDto(HvacAiRecommendation r) {
        return HvacDtos.AiRecommendationResponse.builder()
                .id(r.getId())
                .recommendationType(r.getRecommendationType())
                .sourceEngine(r.getSourceEngine())
                .recommendedMode(r.getRecommendedMode())
                .targetTemperature(r.getTargetTemperature())
                .fanLevel(r.getFanLevel())
                .ventilationLevel(r.getVentilationLevel())
                .estimatedEnergyConsumption(r.getEstimatedEnergyConsumption())
                .optimizationObjective(r.getOptimizationObjective())
                .explanation(r.getExplanation())
                .confidence(r.getConfidence())
                .status(r.getStatus())
                .safetyNote(r.getSafetyNote())
                .createdAt(r.getCreatedAt())
                .appliedAt(r.getAppliedAt())
                .build();
    }

    public static HvacDtos.OperationHistoryResponse toOperationHistoryDto(HvacOperationHistory h) {
        return HvacDtos.OperationHistoryResponse.builder()
                .id(h.getId())
                .configurationSnapshot(h.getConfigurationSnapshot())
                .decisionSource(h.getDecisionSource())
                .explanation(h.getExplanation())
                .actorUsername(h.getActorUsername())
                .createdAt(h.getCreatedAt())
                .build();
    }
}
