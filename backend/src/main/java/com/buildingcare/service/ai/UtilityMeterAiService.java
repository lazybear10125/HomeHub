package com.buildingcare.service.ai;

import com.buildingcare.config.AiProperties;
import com.buildingcare.dto.finance.UtilityDtos;
import com.buildingcare.entity.Apartment;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UtilityBillingPeriod;
import com.buildingcare.entity.UtilityMeterReading;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UtilityPeriodStatus;
import com.buildingcare.entity.enums.UtilityReadingStatus;
import com.buildingcare.entity.enums.UtilityType;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.exception.ServiceUnavailableException;
import com.buildingcare.repository.ApartmentRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.repository.UtilityBillingPeriodRepository;
import com.buildingcare.repository.UtilityMeterReadingRepository;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ActivityLogService;
import com.buildingcare.service.FileStorageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class UtilityMeterAiService {

    private static final BigDecimal SPIKE_MULTIPLIER = new BigDecimal("2.5");
    private static final BigDecimal SPIKE_MIN_ELEC = new BigDecimal("500");
    private static final BigDecimal SPIKE_MIN_WATER = new BigDecimal("50");

    private final LlmProviderClient llmProviderClient;
    private final AiProperties aiProperties;
    private final FileStorageService fileStorageService;
    private final ApartmentRepository apartmentRepository;
    private final UtilityMeterReadingRepository readingRepository;
    private final UtilityBillingPeriodRepository periodRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;
    private final ObjectMapper objectMapper;

    @Transactional
    public UtilityDtos.AiMeterScanResponse scanMeterImage(
            Long apartmentId,
            UtilityType expectedUtilityType,
            int billingYear,
            int billingMonth,
            MultipartFile file) {

        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(apartmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));

        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        UtilityBillingPeriod period = periodRepository
                .findByUtilityTypeAndBillingYearAndBillingMonth(expectedUtilityType, billingYear, billingMonth)
                .orElse(null);

        if (period != null && period.getStatus() != UtilityPeriodStatus.OPEN && !SecurityUtils.hasRole(RoleCode.ADMIN)) {
            throw new BusinessException("Kỳ ghi chỉ số " + billingMonth + "/" + billingYear + " đã bị khóa");
        }

        UtilityMeterReading entity = readingRepository
                .findByApartmentIdAndUtilityTypeAndBillingYearAndBillingMonth(
                        apartment.getId(), expectedUtilityType, billingYear, billingMonth)
                .orElseGet(() -> UtilityMeterReading.builder()
                        .apartment(apartment)
                        .period(period)
                        .utilityType(expectedUtilityType)
                        .billingYear(billingYear)
                        .billingMonth(billingMonth)
                        .previousIndex(resolvePreviousIndex(apartment.getId(), expectedUtilityType, billingYear, billingMonth))
                        .status(UtilityReadingStatus.NOT_RECORDED)
                        .build());

        if (entity.getStatus() == UtilityReadingStatus.BILLED || entity.getBilledInvoiceId() != null) {
            throw new BusinessException("Chỉ số căn hộ " + apartment.getApartmentCode() + " đã lập hóa đơn, không thể ghi đè");
        }

        if (SecurityUtils.hasRole(RoleCode.TECHNICIAN)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.ACCOUNTANT)) {
            boolean assignedOnPeriod = period != null && period.getAssignedUser() != null
                    && period.getAssignedUser().getId().equals(actor.getId());
            boolean assignedOnReading = entity.getAssignedTechnician() != null
                    && entity.getAssignedTechnician().getId().equals(actor.getId());
            if (!assignedOnPeriod && !assignedOnReading) {
                throw new ForbiddenException("Bạn chưa được phân công ghi chỉ số cho kỳ hoặc căn hộ này");
            }
        }

        // Store meter photo persistently (Cloudinary when configured, local /uploads otherwise)
        FileStorageService.StoredFile stored = fileStorageService.storeImage(file);
        byte[] imageBytes;
        try {
            imageBytes = file.getBytes();
        } catch (IOException ex) {
            throw new BusinessException("Không thể đọc dữ liệu ảnh đồng hồ");
        }

        entity.setMeterImageUrl(stored.url());
        entity.setRecordedBy(actor);
        if (entity.getPeriod() == null && period != null) {
            entity.setPeriod(period);
        }

        BigDecimal previousIndex = entity.getPreviousIndex() != null
                ? entity.getPreviousIndex()
                : resolvePreviousIndex(apartment.getId(), expectedUtilityType, billingYear, billingMonth);
        entity.setPreviousIndex(previousIndex);

        // Graceful handling when AI provider/key is not configured
        if (!llmProviderClient.isConfigured()) {
            entity.setAiMethod("MANUAL_FALLBACK");
            entity.setAiImageQuality("UNKNOWN");
            entity.setAiRawNote("AI chưa được cấu hình. Ảnh đã được lưu, vui lòng nhập chỉ số thủ công.");
            entity.setStatus(entity.getCurrentIndex() != null ? UtilityReadingStatus.PENDING_CONFIRMATION : UtilityReadingStatus.NOT_RECORDED);
            entity = readingRepository.save(entity);

            return UtilityDtos.AiMeterScanResponse.builder()
                    .readingId(entity.getId())
                    .apartmentId(apartment.getId())
                    .apartmentCode(apartment.getApartmentCode())
                    .expectedUtilityType(expectedUtilityType)
                    .detectedUtilityType(null)
                    .aiAvailable(false)
                    .readable(false)
                    .previousIndex(previousIndex)
                    .aiMethod("MANUAL_FALLBACK")
                    .imageQuality("UNKNOWN")
                    .meterImageUrl(stored.url())
                    .status(entity.getStatus())
                    .message("AI nhận diện hiện chưa khả dụng (chưa cấu hình API Key). Ảnh đã lưu an toàn, vui lòng nhập chỉ số thủ công.")
                    .build();
        }

        // Call Vision AI without sending resident PII
        try {
            LlmProviderClient.LlmVisionPrompt prompt = buildMeterVisionPrompt(expectedUtilityType, stored.contentType(), imageBytes);
            LlmProviderClient.LlmVisionResult visionResult = llmProviderClient.generateStructuredJsonWithImage(prompt);
            ParsedVisionOutput parsed = parseVisionJson(visionResult.jsonText());

            LocalDateTime detectedAt = LocalDateTime.now();
            entity.setAiDetectedAt(detectedAt);
            entity.setAiModel(visionResult.modelName() != null && !visionResult.modelName().isBlank()
                    ? visionResult.modelName()
                    : aiProperties.getModel());
            entity.setAiMethod("GEMINI_VISION");
            entity.setAiImageQuality(parsed.imageQuality());
            entity.setAiConfidence(parsed.confidence());
            entity.setAiDetectedUtilityType(parsed.detectedUtilityType());
            entity.setAiDetectedIndex(parsed.meterReading());
            entity.setAiRawNote(truncate(parsed.reason(), 500));

            if (!parsed.readable() || parsed.meterReading() == null) {
                entity.setAnomalyFlag(true);
                entity.setAnomalyReason(parsed.reason() != null && !parsed.reason().isBlank()
                        ? truncate(parsed.reason(), 300)
                        : "Ảnh mờ, thiếu sáng hoặc không đọc rõ mặt số đồng hồ");
                entity.setStatus(UtilityReadingStatus.ANOMALY);
                entity = readingRepository.save(entity);

                return UtilityDtos.AiMeterScanResponse.builder()
                        .readingId(entity.getId())
                        .apartmentId(apartment.getId())
                        .apartmentCode(apartment.getApartmentCode())
                        .expectedUtilityType(expectedUtilityType)
                        .detectedUtilityType(parsed.detectedUtilityType())
                        .aiAvailable(true)
                        .readable(false)
                        .previousIndex(previousIndex)
                        .confidence(parsed.confidence())
                        .aiModel(entity.getAiModel())
                        .aiMethod("GEMINI_VISION")
                        .imageQuality(parsed.imageQuality())
                        .meterImageUrl(stored.url())
                        .detectedAt(detectedAt)
                        .anomalyFlag(true)
                        .anomalyReason(entity.getAnomalyReason())
                        .status(entity.getStatus())
                        .message("Ảnh đồng hồ không đọc rõ chỉ số (" + parsed.imageQuality() + "). Vui lòng chụp lại rõ nét hoặc nhập thủ công.")
                        .build();
            }

            // Detect anomalies against previous reading & historical consumption
            AnomalyEvaluation anomaly = evaluateAnomaly(
                    apartment.getId(), expectedUtilityType, billingYear, billingMonth,
                    previousIndex, parsed.meterReading(), parsed.detectedUtilityType());

            entity.setCurrentIndex(parsed.meterReading());
            entity.setConsumption(parsed.meterReading().subtract(previousIndex));
            entity.setRecordedAt(detectedAt);
            entity.setAnomalyFlag(anomaly.flag());
            entity.setAnomalyReason(anomaly.reason());
            // Never auto-confirm AI readings; staff must explicitly confirm
            entity.setStatus(anomaly.flag() ? UtilityReadingStatus.ANOMALY : UtilityReadingStatus.PENDING_CONFIRMATION);
            entity.setConfirmedBy(null);
            entity.setConfirmedAt(null);
            entity = readingRepository.save(entity);

            activityLogService.log(actor.getId(), actor.getUsername(), "AI_SCAN_UTILITY_METER",
                    "UTILITY_READING", entity.getId(),
                    "AI đọc đồng hồ " + expectedUtilityType + " căn hộ " + apartment.getApartmentCode()
                            + ": " + parsed.meterReading() + " (confidence=" + parsed.confidence() + ")");

            return UtilityDtos.AiMeterScanResponse.builder()
                    .readingId(entity.getId())
                    .apartmentId(apartment.getId())
                    .apartmentCode(apartment.getApartmentCode())
                    .expectedUtilityType(expectedUtilityType)
                    .detectedUtilityType(parsed.detectedUtilityType())
                    .aiAvailable(true)
                    .readable(true)
                    .aiDetectedIndex(parsed.meterReading())
                    .previousIndex(previousIndex)
                    .estimatedConsumption(parsed.meterReading().subtract(previousIndex))
                    .confidence(parsed.confidence())
                    .aiModel(entity.getAiModel())
                    .aiMethod("GEMINI_VISION")
                    .imageQuality(parsed.imageQuality())
                    .meterImageUrl(stored.url())
                    .detectedAt(detectedAt)
                    .anomalyFlag(anomaly.flag())
                    .anomalyReason(anomaly.reason())
                    .status(entity.getStatus())
                    .message(anomaly.flag()
                            ? "AI đã đọc chỉ số nhưng phát hiện bất thường: " + anomaly.reason()
                            : "AI đã nhận diện chỉ số. Vui lòng kiểm tra ảnh và xác nhận trước khi tính tiền.")
                    .build();

        } catch (ServiceUnavailableException ex) {
            log.warn("AI meter scan unavailable: {}", ex.getMessage());
            entity.setAiMethod("GEMINI_VISION_FALLBACK");
            entity.setAiRawNote("AI tạm thời không phản hồi. Ảnh đã được lưu, vui lòng nhập thủ công.");
            entity = readingRepository.save(entity);

            return UtilityDtos.AiMeterScanResponse.builder()
                    .readingId(entity.getId())
                    .apartmentId(apartment.getId())
                    .apartmentCode(apartment.getApartmentCode())
                    .expectedUtilityType(expectedUtilityType)
                    .aiAvailable(false)
                    .readable(false)
                    .previousIndex(previousIndex)
                    .aiMethod("GEMINI_VISION_FALLBACK")
                    .meterImageUrl(stored.url())
                    .status(entity.getStatus())
                    .message((ex.getMessage() != null && !ex.getMessage().isBlank())
                            ? ex.getMessage()
                            : "AI tạm thời không khả dụng. Ảnh đã được lưu, bạn có thể nhập chỉ số thủ công.")
                    .build();
        }
    }

    public AnomalyEvaluation evaluateAnomaly(
            Long apartmentId,
            UtilityType expectedType,
            int year,
            int month,
            BigDecimal previousIndex,
            BigDecimal currentIndex,
            UtilityType detectedType) {

        if (detectedType != null && detectedType != expectedType) {
            return new AnomalyEvaluation(true,
                    "Ảnh nhận diện là đồng hồ " + detectedType.name() + ", khác loại kỳ đang ghi (" + expectedType.name() + ")");
        }
        if (currentIndex.compareTo(previousIndex) < 0) {
            return new AnomalyEvaluation(true,
                    "Chỉ số mới (" + currentIndex.toPlainString() + ") nhỏ hơn chỉ số kỳ trước (" + previousIndex.toPlainString() + ")");
        }

        BigDecimal consumption = currentIndex.subtract(previousIndex);
        List<UtilityMeterReading> history = readingRepository.findRecordedBefore(apartmentId, expectedType, year, month);
        List<BigDecimal> pastConsumptions = history.stream()
                .limit(6)
                .map(UtilityMeterReading::getConsumption)
                .filter(c -> c != null && c.compareTo(BigDecimal.ZERO) > 0)
                .toList();

        if (!pastConsumptions.isEmpty()) {
            BigDecimal sum = pastConsumptions.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal avg = sum.divide(BigDecimal.valueOf(pastConsumptions.size()), 2, RoundingMode.HALF_UP);
            BigDecimal threshold = avg.multiply(SPIKE_MULTIPLIER);
            BigDecimal minFloor = expectedType == UtilityType.ELECTRICITY ? new BigDecimal("100") : new BigDecimal("15");
            if (avg.compareTo(BigDecimal.ZERO) > 0 && consumption.compareTo(threshold) > 0 && consumption.compareTo(minFloor) > 0) {
                return new AnomalyEvaluation(true,
                        "Tiêu thụ tăng đột biến (" + consumption.toPlainString() + " so với TB " + avg.toPlainString() + ")");
            }
        } else {
            BigDecimal extremeThreshold = expectedType == UtilityType.ELECTRICITY ? SPIKE_MIN_ELEC.multiply(new BigDecimal("4")) : SPIKE_MIN_WATER.multiply(new BigDecimal("4"));
            if (consumption.compareTo(extremeThreshold) > 0) {
                return new AnomalyEvaluation(true,
                        "Sản lượng tiêu thụ bất thường (" + consumption.toPlainString() + ")");
            }
        }
        return new AnomalyEvaluation(false, null);
    }

    @Transactional(readOnly = true)
    public UtilityDtos.AiAnomalyAnalysisResponse analyzeConsumptionAnomaly(Long readingId) {
        UtilityMeterReading reading = readingRepository.findById(readingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi chỉ số điện/nước"));

        Apartment apt = reading.getApartment();
        UtilityType type = reading.getUtilityType();
        BigDecimal currentConsumption = reading.getConsumption() != null ? reading.getConsumption() : BigDecimal.ZERO;

        List<UtilityMeterReading> history = readingRepository.findRecordedBefore(
                apt.getId(), type, reading.getBillingYear(), reading.getBillingMonth());
        List<BigDecimal> pastConsumptions = history.stream()
                .limit(6)
                .map(UtilityMeterReading::getConsumption)
                .filter(c -> c != null && c.compareTo(BigDecimal.ZERO) > 0)
                .toList();

        BigDecimal avg = BigDecimal.ZERO;
        if (!pastConsumptions.isEmpty()) {
            avg = pastConsumptions.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(pastConsumptions.size()), 2, RoundingMode.HALF_UP);
        }
        BigDecimal spikeRatio = avg.compareTo(BigDecimal.ZERO) > 0
                ? currentConsumption.divide(avg, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        String periodLabel = String.format("%02d/%d", reading.getBillingMonth(), reading.getBillingYear());
        String unit = type == UtilityType.ELECTRICITY ? "kWh" : "m³";

        if (aiProperties.isEnabled() && llmProviderClient.isConfigured()) {
            try {
                LlmProviderClient.LlmPrompt prompt = buildAnomalyAnalysisPrompt(
                        apt.getApartmentCode(), type, periodLabel, unit,
                        currentConsumption, avg, spikeRatio, pastConsumptions, reading.getAnomalyReason());
                String raw = llmProviderClient.generateStructuredJson(prompt);
                JsonNode node = objectMapper.readTree(raw);
                String severity = normalizeSeverity(node.path("severity").asText("MEDIUM"));
                String summary = node.path("summary").asText("").trim();
                String recommendation = node.path("recommendation").asText("").trim();
                List<String> causes = new java.util.ArrayList<>();
                if (node.path("possibleCauses").isArray()) {
                    for (JsonNode c : node.path("possibleCauses")) {
                        String txt = c.asText("").trim();
                        if (!txt.isEmpty()) causes.add(txt);
                    }
                }
                if (!summary.isEmpty() && !recommendation.isEmpty() && !causes.isEmpty()) {
                    return UtilityDtos.AiAnomalyAnalysisResponse.builder()
                            .readingId(reading.getId())
                            .apartmentCode(apt.getApartmentCode())
                            .utilityType(type)
                            .billingPeriod(periodLabel)
                            .currentConsumption(currentConsumption)
                            .averageConsumption(avg)
                            .spikeRatio(spikeRatio)
                            .severity(severity)
                            .summary(summary)
                            .possibleCauses(causes)
                            .recommendation(recommendation)
                            .sourceEngine("GEMINI")
                            .anomalyReason(reading.getAnomalyReason())
                            .build();
                }
            } catch (Exception ex) {
                log.warn("Gemini utility anomaly analysis failed, using rule-based fallback: {}", ex.getMessage());
            }
        }

        return buildRuleBasedAnomalyAnalysis(
                reading, apt.getApartmentCode(), type, periodLabel, unit, currentConsumption, avg, spikeRatio);
    }

    private UtilityDtos.AiAnomalyAnalysisResponse buildRuleBasedAnomalyAnalysis(
            UtilityMeterReading reading,
            String apartmentCode,
            UtilityType type,
            String periodLabel,
            String unit,
            BigDecimal currentConsumption,
            BigDecimal avg,
            BigDecimal spikeRatio) {
        boolean isHigh = spikeRatio.compareTo(new BigDecimal("3.0")) >= 0
                || (type == UtilityType.ELECTRICITY && currentConsumption.compareTo(new BigDecimal("1500")) > 0)
                || (type == UtilityType.WATER && currentConsumption.compareTo(new BigDecimal("80")) > 0);
        String severity = isHigh ? "HIGH" : (reading.isAnomalyFlag() ? "MEDIUM" : "LOW");

        String summary = avg.compareTo(BigDecimal.ZERO) > 0
                ? String.format("Căn hộ %s tiêu thụ %s %s trong kỳ %s, gấp %s lần mức trung bình 6 kỳ trước (%s %s).",
                        apartmentCode, currentConsumption.toPlainString(), unit, periodLabel,
                        spikeRatio.toPlainString(), avg.toPlainString(), unit)
                : String.format("Căn hộ %s tiêu thụ %s %s trong kỳ %s.",
                        apartmentCode, currentConsumption.toPlainString(), unit, periodLabel);

        List<String> causes = type == UtilityType.WATER
                ? List.of(
                        "Khả năng rò rỉ đường ống nước âm tường, bồn cầu hoặc van phao bồn chứa.",
                        "Sai sót khi đọc hoặc nhập nhầm chữ số trên đồng hồ nước.",
                        "Số lượng người sinh hoạt hoặc tần suất sử dụng nước tăng đột biến trong tháng.")
                : List.of(
                        "Thiết bị làm lạnh/điều hòa hoặc bình nóng lạnh hoạt động liên tục bất thường.",
                        "Sai sót khi đọc hoặc nhập nhầm chỉ số công tơ điện.",
                        "Phát sinh thêm thiết bị công suất lớn trong căn hộ.");

        String recommendation = type == UtilityType.WATER
                ? "Cử kỹ thuật viên kiểm tra thực tế đồng hồ nước, khóa tổng khi không dùng để kiểm tra rò rỉ và đối chiếu lại ảnh đồng hồ trước khi xác nhận hóa đơn."
                : "Đối chiếu ảnh công tơ điện, kiểm tra aptomat/thiết bị tiêu thụ lớn và thông báo cho cư dân căn hộ xác nhận trước khi lập hóa đơn.";

        return UtilityDtos.AiAnomalyAnalysisResponse.builder()
                .readingId(reading.getId())
                .apartmentCode(apartmentCode)
                .utilityType(type)
                .billingPeriod(periodLabel)
                .currentConsumption(currentConsumption)
                .averageConsumption(avg)
                .spikeRatio(spikeRatio)
                .severity(severity)
                .summary(summary)
                .possibleCauses(causes)
                .recommendation(recommendation)
                .sourceEngine("RULE_BASED_FALLBACK")
                .anomalyReason(reading.getAnomalyReason())
                .build();
    }

    private LlmProviderClient.LlmPrompt buildAnomalyAnalysisPrompt(
            String apartmentCode,
            UtilityType type,
            String periodLabel,
            String unit,
            BigDecimal currentConsumption,
            BigDecimal avg,
            BigDecimal spikeRatio,
            List<BigDecimal> pastConsumptions,
            String anomalyReason) {
        String systemPrompt = """
                You are an AI Utility Analyst for HomeHub apartment building management.
                Analyze abnormal electricity or water consumption for an apartment based strictly on provided meter metrics.
                Respond in Vietnamese with concise, practical explanations and strictly match the JSON schema.
                """;
        String userPrompt = String.format(
                "Căn hộ: %s | Loại: %s | Kỳ: %s | Tiêu thụ kỳ này: %s %s | TB 6 kỳ trước: %s %s | Tỷ lệ tăng: %sx | Lịch sử gần đây: %s | Cảnh báo rule-based: %s",
                apartmentCode, type.name(), periodLabel,
                currentConsumption.toPlainString(), unit,
                avg.toPlainString(), unit,
                spikeRatio.toPlainString(),
                pastConsumptions,
                anomalyReason != null ? anomalyReason : "Không có");

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "OBJECT");
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("severity", Map.of("type", "STRING", "enum", List.of("LOW", "MEDIUM", "HIGH")));
        props.put("summary", Map.of("type", "STRING"));
        props.put("possibleCauses", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        props.put("recommendation", Map.of("type", "STRING"));
        schema.put("properties", props);
        schema.put("required", List.of("severity", "summary", "possibleCauses", "recommendation"));
        return new LlmProviderClient.LlmPrompt(
                systemPrompt,
                List.of(new LlmProviderClient.LlmTurn("user", userPrompt)),
                schema);
    }

    private String normalizeSeverity(String raw) {
        if ("HIGH".equalsIgnoreCase(raw) || "LOW".equalsIgnoreCase(raw)) {
            return raw.toUpperCase();
        }
        return "MEDIUM";
    }

    private BigDecimal resolvePreviousIndex(Long apartmentId, UtilityType utilityType, int year, int month) {
        List<UtilityMeterReading> previousList = readingRepository.findRecordedBefore(apartmentId, utilityType, year, month);
        if (!previousList.isEmpty() && previousList.get(0).getCurrentIndex() != null) {
            return previousList.get(0).getCurrentIndex();
        }
        return BigDecimal.ZERO;
    }

    private LlmProviderClient.LlmVisionPrompt buildMeterVisionPrompt(UtilityType expectedType, String mimeType, byte[] imageBytes) {
        String systemPrompt = """
                You are an OCR & Vision specialist reading residential electricity (kWh) and water (m3) utility meters.
                Read ONLY the meter dial digits and meter type visible in the image.
                Rules:
                1. If image is blurry, dark, occluded, overexposed, or does not clearly show a utility meter display, set readable=false, imageQuality to BLURRY, LOW_LIGHT, or UNREADABLE, and meterReading=null.
                2. Identify detectedUtilityType as ELECTRICITY, WATER, or UNKNOWN.
                3. Do not guess digits that cannot be seen. Return numeric meterReading with up to 2 decimal places when readable=true.
                4. Return strict JSON matching the schema.
                """;
        String userText = "Expected utility meter type: " + expectedType.name()
                + ". Inspect the meter image, verify meter type, quality, reading value, and confidence (0.0 to 1.0).";

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "OBJECT");
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("detectedUtilityType", Map.of("type", "STRING", "enum", List.of("ELECTRICITY", "WATER", "UNKNOWN")));
        props.put("readable", Map.of("type", "BOOLEAN"));
        props.put("imageQuality", Map.of("type", "STRING", "enum", List.of("CLEAR", "BLURRY", "LOW_LIGHT", "UNREADABLE")));
        props.put("meterReading", Map.of("type", "NUMBER", "nullable", true));
        props.put("confidence", Map.of("type", "NUMBER"));
        props.put("reason", Map.of("type", "STRING"));
        schema.put("properties", props);
        schema.put("required", List.of("detectedUtilityType", "readable", "imageQuality", "confidence", "reason"));

        return new LlmProviderClient.LlmVisionPrompt(systemPrompt, userText, imageBytes, mimeType, schema);
    }

    private ParsedVisionOutput parseVisionJson(String rawJson) {
        try {
            String cleaned = rawJson.trim();
            if (cleaned.startsWith("```")) {
                cleaned = cleaned.replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "").trim();
            }
            if (!cleaned.startsWith("{")) {
                int firstBrace = cleaned.indexOf('{');
                int lastBrace = cleaned.lastIndexOf('}');
                if (firstBrace >= 0 && lastBrace > firstBrace) {
                    cleaned = cleaned.substring(firstBrace, lastBrace + 1).trim();
                }
            }
            JsonNode node = objectMapper.readTree(cleaned);
            String typeStr = node.path("detectedUtilityType").asText("UNKNOWN").toUpperCase();
            UtilityType detectedType = "ELECTRICITY".equals(typeStr)
                    ? UtilityType.ELECTRICITY
                    : ("WATER".equals(typeStr) ? UtilityType.WATER : null);
            boolean readable = node.path("readable").asBoolean(false);
            String quality = node.path("imageQuality").asText("UNREADABLE").toUpperCase();
            BigDecimal reading = null;
            if (node.has("meterReading") && !node.get("meterReading").isNull() && node.get("meterReading").isNumber()) {
                reading = node.get("meterReading").decimalValue().setScale(2, RoundingMode.HALF_UP);
                if (reading.compareTo(BigDecimal.ZERO) < 0) {
                    readable = false;
                    reading = null;
                }
            }
            BigDecimal confidence = BigDecimal.ZERO;
            if (node.has("confidence") && node.get("confidence").isNumber()) {
                confidence = node.get("confidence").decimalValue().setScale(4, RoundingMode.HALF_UP);
                if (confidence.compareTo(BigDecimal.ONE) > 0 && confidence.compareTo(new BigDecimal("100")) <= 0) {
                    confidence = confidence.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
                }
            }
            String reason = node.path("reason").asText("");
            return new ParsedVisionOutput(detectedType, readable, quality, reading, confidence, reason);
        } catch (Exception ex) {
            log.warn("Invalid AI vision JSON output: {}", ex.getMessage());
            return new ParsedVisionOutput(null, false, "UNREADABLE", null, BigDecimal.ZERO,
                    "AI trả về dữ liệu không hợp lệ, vui lòng chụp lại ảnh hoặc nhập thủ công.");
        }
    }

    private String truncate(String val, int maxLen) {
        if (val == null || val.length() <= maxLen) return val;
        return val.substring(0, maxLen);
    }

    private record ParsedVisionOutput(
            UtilityType detectedUtilityType,
            boolean readable,
            String imageQuality,
            BigDecimal meterReading,
            BigDecimal confidence,
            String reason
    ) {}

    public record AnomalyEvaluation(boolean flag, String reason) {}
}
