package com.buildingcare.service.ai;

import com.buildingcare.config.AiProperties;
import com.buildingcare.entity.InspectionChecklistItem;
import com.buildingcare.entity.InspectionRequest;
import com.buildingcare.entity.MaintenanceLog;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.MaintenanceLogRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class InspectionAiService {

    private static final DateTimeFormatter DT_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final LlmProviderClient llmProviderClient;
    private final AiProperties aiProperties;
    private final MaintenanceLogRepository maintenanceLogRepository;
    private final ObjectMapper objectMapper;

    public record GeneratedChecklistItem(
            String criteriaName,
            String requirementDescription,
            boolean mandatory,
            String remediationSuggestion,
            boolean aiGenerated
    ) {}

    public record AiAnalysisBundle(
            String overallAssessment,
            int completionPercentage,
            List<String> passedItems,
            List<String> failedItems,
            List<String> missingEvidence,
            InspectionRiskLevel riskLevel,
            List<String> issues,
            List<String> recommendations,
            InspectionSuggestedDecision suggestedDecision,
            String summary,
            String recordTitle,
            String recordContent,
            boolean aiGenerated,
            String modelName,
            String fallbackReason
    ) {}

    @Transactional(readOnly = true)
    public List<GeneratedChecklistItem> generateChecklistItems(InspectionRequest req) {
        if (!llmProviderClient.isConfigured()) {
            return fallbackChecklistForWorkType(req.getWorkType());
        }

        try {
            String userPrompt = buildChecklistPrompt(req);
            LlmProviderClient.LlmPrompt prompt = new LlmProviderClient.LlmPrompt(
                    """
                    Bạn là AI Inspection Agent chuyên kiểm tra và nghiệm thu kỹ thuật tòa nhà.
                    Nhiệm vụ: Tạo danh sách 5 đến 7 tiêu chí kiểm tra nghiệm thu phù hợp đúng với loại công việc, thiết bị và lịch sử bảo trì.
                    Trả về JSON hợp lệ theo schema: { "items": [ { "criteriaName": "...", "requirementDescription": "...", "mandatory": true, "remediationSuggestion": "..." } ] }.
                    Viết tiếng Việt rõ ràng, chuyên nghiệp, thực tế.
                    """,
                    List.of(new LlmProviderClient.LlmTurn("user", userPrompt)),
                    buildChecklistSchema()
            );

            String raw = llmProviderClient.generateStructuredJson(prompt);
            List<GeneratedChecklistItem> parsed = parseChecklistJson(raw);
            if (parsed.size() >= 3) {
                return parsed;
            }
            log.warn("AI checklist returned too few items ({}), falling back to rule-based template", parsed.size());
        } catch (Exception ex) {
            log.warn("AI checklist generation failed, using fallback template: {}", ex.getMessage());
        }
        return fallbackChecklistForWorkType(req.getWorkType());
    }

    @Transactional(readOnly = true)
    public AiAnalysisBundle analyzeInspection(InspectionRequest req, List<InspectionChecklistItem> items) {
        List<String> actualPassed = items.stream()
                .filter(i -> i.getResult() == ChecklistItemResult.PASS)
                .map(InspectionChecklistItem::getCriteriaName)
                .toList();
        List<String> actualFailed = items.stream()
                .filter(i -> i.getResult() == ChecklistItemResult.FAIL)
                .map(InspectionChecklistItem::getCriteriaName)
                .toList();
        List<String> actualPending = items.stream()
                .filter(i -> i.getResult() == ChecklistItemResult.PENDING)
                .map(InspectionChecklistItem::getCriteriaName)
                .toList();
        List<String> actualMissingEvidence = computeMissingEvidence(req, items);

        long answeredCount = items.stream().filter(i -> i.getResult() != ChecklistItemResult.PENDING).count();
        int actualCompletionPct = items.isEmpty() ? 0 : (int) Math.round((answeredCount * 100.0) / items.size());

        if (!llmProviderClient.isConfigured()) {
            return buildFallbackAnalysis(
                    req, items, actualCompletionPct, actualPassed, actualFailed, actualPending, actualMissingEvidence,
                    "Chưa cấu hình Gemini API key; sử dụng phân tích nghiệm thu theo quy tắc kỹ thuật.");
        }

        try {
            String promptText = buildAnalysisPrompt(req, items, actualCompletionPct, actualMissingEvidence);
            LlmProviderClient.LlmPrompt prompt = new LlmProviderClient.LlmPrompt(
                    """
                    Bạn là AI Inspection & Acceptance Agent hỗ trợ Ban quản lý tòa nhà HomeHub BuildingCare.
                    Nhiệm vụ: Phân tích kết quả kiểm tra thực tế từ nhân viên kỹ thuật và soạn dự thảo biên bản nghiệm thu.
                    QUY TẮC BẮT BUỘC:
                    1. Không tự bịa dữ liệu kiểm tra. Chỉ dựa vào kết quả PASS / FAIL / NOT_APPLICABLE / PENDING và ghi chú được cung cấp.
                    2. Không kết luận PASS nếu còn hạng mục FAIL hoặc còn hạng mục bắt buộc chưa kiểm tra (PENDING).
                    3. Phân biệt rõ kết quả do nhân viên nhập và nhận định đề xuất của AI. AI KHÔNG tự phê duyệt nghiệm thu.
                    4. Trả về JSON đúng schema được yêu cầu bằng tiếng Việt.
                    """,
                    List.of(new LlmProviderClient.LlmTurn("user", promptText)),
                    buildAnalysisSchema()
            );

            String rawJson = llmProviderClient.generateStructuredJson(prompt);
            String modelName = aiProperties.getModel() != null && !aiProperties.getModel().isBlank()
                    ? aiProperties.getModel()
                    : "gemini";
            return parseAndGuardAnalysisJson(
                    rawJson, req, items, actualCompletionPct, actualPassed, actualFailed, actualPending, actualMissingEvidence, modelName);
        } catch (Exception ex) {
            log.warn("AI inspection analysis failed, using fallback: {}", ex.getMessage());
            return buildFallbackAnalysis(
                    req, items, actualCompletionPct, actualPassed, actualFailed, actualPending, actualMissingEvidence,
                    "Không thể kết nối AI (" + ex.getMessage() + "). Hệ thống đã phân tích theo quy tắc kỹ thuật.");
        }
    }

    private String buildChecklistPrompt(InspectionRequest req) {
        StringBuilder sb = new StringBuilder();
        sb.append("Thông tin yêu cầu nghiệm thu:\n");
        sb.append("- Mã yêu cầu: ").append(req.getRequestCode()).append("\n");
        sb.append("- Tiêu đề công việc: ").append(req.getTitle()).append("\n");
        sb.append("- Loại công việc: ").append(req.getWorkType()).append("\n");
        if (req.getFloor() != null) {
            sb.append("- Tầng: Tầng ").append(req.getFloor().getFloorNumber())
              .append(" (").append(req.getFloor().getZoneType()).append(")\n");
        }
        if (req.getLocationDetail() != null) {
            sb.append("- Vị trí chi tiết: ").append(req.getLocationDetail()).append("\n");
        }
        if (req.getAsset() != null) {
            sb.append("- Thiết bị liên quan: ").append(req.getAsset().getCode())
              .append(" - ").append(req.getAsset().getName())
              .append(" (Nhóm: ").append(req.getAsset().getCategory())
              .append(", Trạng thái: ").append(req.getAsset().getStatus()).append(")\n");
            List<MaintenanceLog> logs = maintenanceLogRepository.findByAssetIdOrderByPerformedAtDesc(req.getAsset().getId());
            if (!logs.isEmpty()) {
                sb.append("- Lịch sử bảo trì gần đây:\n");
                logs.stream().limit(3).forEach(l -> sb.append("  * ")
                        .append(l.getPerformedAt().format(DT_FORMAT))
                        .append(" [").append(l.getResult()).append("]: ")
                        .append(l.getSummary()).append("\n"));
            }
        }
        sb.append("- Mô tả thực hiện của kỹ thuật viên: ").append(req.getExecutionSummary()).append("\n");
        return sb.toString();
    }

    private String buildAnalysisPrompt(
            InspectionRequest req,
            List<InspectionChecklistItem> items,
            int actualCompletionPct,
            List<String> actualMissingEvidence) {
        StringBuilder sb = new StringBuilder();
        sb.append(buildChecklistPrompt(req));
        sb.append("- Lần kiểm tra (round): ").append(req.getReworkRound()).append("\n");
        sb.append("- Tỷ lệ hoàn thành thực tế: ").append(actualCompletionPct).append("%\n");
        sb.append("- Ảnh minh chứng đính kèm ở yêu cầu: ")
          .append(req.getEvidenceImagesJson() != null && !req.getEvidenceImagesJson().equals("[]") ? "Có" : "Chưa có")
          .append("\n\nChecklist đã thực hiện:\n");
        for (InspectionChecklistItem item : items) {
            sb.append(String.format("%d. [%s] %s (Bắt buộc: %s) | Kết quả: %s | Ảnh minh chứng: %s | Ghi chú: %s\n",
                    item.getItemOrder(),
                    item.getId(),
                    item.getCriteriaName(),
                    item.isMandatory() ? "Có" : "Không",
                    item.getResult().name(),
                    item.getEvidenceImageUrl() != null && !item.getEvidenceImageUrl().isBlank() ? "Có" : "Không",
                    item.getNote() != null ? item.getNote() : "Không có"
            ));
        }
        if (!actualMissingEvidence.isEmpty()) {
            sb.append("\nCảnh báo thiếu minh chứng phát hiện sơ bộ: ").append(String.join("; ", actualMissingEvidence)).append("\n");
        }
        sb.append("\nHãy phân tích kết quả trên và tạo dự thảo biên bản nghiệm thu.");
        return sb.toString();
    }

    private Map<String, Object> buildChecklistSchema() {
        Map<String, Object> itemProps = new LinkedHashMap<>();
        itemProps.put("criteriaName", Map.of("type", "STRING"));
        itemProps.put("requirementDescription", Map.of("type", "STRING"));
        itemProps.put("mandatory", Map.of("type", "BOOLEAN"));
        itemProps.put("remediationSuggestion", Map.of("type", "STRING"));

        Map<String, Object> itemSchema = new LinkedHashMap<>();
        itemSchema.put("type", "OBJECT");
        itemSchema.put("properties", itemProps);
        itemSchema.put("required", List.of("criteriaName", "requirementDescription", "mandatory", "remediationSuggestion"));

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("type", "OBJECT");
        root.put("properties", Map.of("items", Map.of("type", "ARRAY", "items", itemSchema)));
        root.put("required", List.of("items"));
        return root;
    }

    private Map<String, Object> buildAnalysisSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("overallAssessment", Map.of("type", "STRING"));
        props.put("completionPercentage", Map.of("type", "INTEGER"));
        props.put("passedItems", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        props.put("failedItems", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        props.put("missingEvidence", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        props.put("riskLevel", Map.of("type", "STRING"));
        props.put("issues", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        props.put("recommendations", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        props.put("suggestedDecision", Map.of("type", "STRING"));
        props.put("summary", Map.of("type", "STRING"));
        props.put("recordTitle", Map.of("type", "STRING"));
        props.put("recordContent", Map.of("type", "STRING"));

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "OBJECT");
        schema.put("properties", props);
        schema.put("required", List.of(
                "overallAssessment", "completionPercentage", "passedItems", "failedItems",
                "missingEvidence", "riskLevel", "issues", "recommendations",
                "suggestedDecision", "summary", "recordTitle", "recordContent"));
        return schema;
    }

    private List<GeneratedChecklistItem> parseChecklistJson(String raw) throws Exception {
        JsonNode root = objectMapper.readTree(stripCodeFence(raw));
        JsonNode itemsNode = root.get("items");
        if (itemsNode == null || !itemsNode.isArray()) {
            throw new IllegalArgumentException("AI không trả về mảng items hợp lệ");
        }
        List<GeneratedChecklistItem> out = new ArrayList<>();
        for (JsonNode n : itemsNode) {
            String name = n.path("criteriaName").asText("").trim();
            String desc = n.path("requirementDescription").asText("").trim();
            if (!name.isBlank() && !desc.isBlank()) {
                out.add(new GeneratedChecklistItem(
                        truncate(name, 250),
                        truncate(desc, 1000),
                        n.path("mandatory").asBoolean(true),
                        truncate(n.path("remediationSuggestion").asText("Kiểm tra và khắc phục lại theo tiêu chuẩn kỹ thuật."), 500),
                        true
                ));
            }
        }
        return out;
    }

    private AiAnalysisBundle parseAndGuardAnalysisJson(
            String rawJson,
            InspectionRequest req,
            List<InspectionChecklistItem> items,
            int actualCompletionPct,
            List<String> actualPassed,
            List<String> actualFailed,
            List<String> actualPending,
            List<String> actualMissingEvidence,
            String modelName) throws Exception {

        JsonNode root = objectMapper.readTree(stripCodeFence(rawJson));
        String overallAssessment = root.path("overallAssessment").asText("").trim();
        String summary = root.path("summary").asText("").trim();
        if (overallAssessment.isBlank() || summary.isBlank()) {
            throw new IllegalArgumentException("AI trả về thiếu overallAssessment hoặc summary");
        }

        InspectionRiskLevel riskLevel = parseRiskLevel(root.path("riskLevel").asText("MEDIUM"));
        InspectionSuggestedDecision suggestedDecision = parseSuggestedDecision(root.path("suggestedDecision").asText("MANUAL_REVIEW"));

        List<String> issues = readStringArray(root.get("issues"));
        List<String> recommendations = readStringArray(root.get("recommendations"));
        List<String> missingEvidence = new ArrayList<>(actualMissingEvidence);
        for (String extra : readStringArray(root.get("missingEvidence"))) {
            if (!missingEvidence.contains(extra)) {
                missingEvidence.add(extra);
            }
        }

        // Backend safety guards: never let AI report PASS if any FAIL or mandatory PENDING exists
        if (!actualFailed.isEmpty()) {
            suggestedDecision = InspectionSuggestedDecision.NEEDS_REWORK;
            if (riskLevel == InspectionRiskLevel.LOW) {
                riskLevel = InspectionRiskLevel.MEDIUM;
            }
        } else if (!actualPending.isEmpty() || !missingEvidence.isEmpty()) {
            if (suggestedDecision == InspectionSuggestedDecision.PASS) {
                suggestedDecision = InspectionSuggestedDecision.MANUAL_REVIEW;
            }
        }

        String recordTitle = root.path("recordTitle").asText("").trim();
        if (recordTitle.isBlank()) {
            recordTitle = "Biên bản nghiệm thu công việc: " + req.getTitle();
        }
        String recordContent = root.path("recordContent").asText("").trim();
        if (recordContent.isBlank()) {
            recordContent = buildDefaultRecordContent(req, items, overallAssessment, recommendations, suggestedDecision);
        }

        return new AiAnalysisBundle(
                overallAssessment,
                actualCompletionPct,
                actualPassed,
                actualFailed,
                missingEvidence,
                riskLevel,
                issues,
                recommendations,
                suggestedDecision,
                truncate(summary, 1000),
                truncate(recordTitle, 250),
                recordContent,
                true,
                modelName,
                null
        );
    }

    private AiAnalysisBundle buildFallbackAnalysis(
            InspectionRequest req,
            List<InspectionChecklistItem> items,
            int actualCompletionPct,
            List<String> actualPassed,
            List<String> actualFailed,
            List<String> actualPending,
            List<String> actualMissingEvidence,
            String fallbackReason) {

        List<String> issues = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();
        InspectionRiskLevel riskLevel;
        InspectionSuggestedDecision suggestedDecision;

        if (!actualFailed.isEmpty()) {
            riskLevel = actualFailed.size() >= 2 ? InspectionRiskLevel.HIGH : InspectionRiskLevel.MEDIUM;
            suggestedDecision = InspectionSuggestedDecision.NEEDS_REWORK;
            for (InspectionChecklistItem item : items) {
                if (item.getResult() == ChecklistItemResult.FAIL) {
                    issues.add("Hạng mục chưa đạt: " + item.getCriteriaName()
                            + (item.getNote() != null && !item.getNote().isBlank() ? " (" + item.getNote() + ")" : ""));
                    recommendations.add(item.getRemediationSuggestion() != null && !item.getRemediationSuggestion().isBlank()
                            ? item.getRemediationSuggestion()
                            : "Khắc phục hạng mục '" + item.getCriteriaName() + "' và kiểm tra lại.");
                }
            }
        } else if (!actualPending.isEmpty()) {
            riskLevel = InspectionRiskLevel.MEDIUM;
            suggestedDecision = InspectionSuggestedDecision.MANUAL_REVIEW;
            issues.add("Còn " + actualPending.size() + " tiêu chí chưa hoàn tất kiểm tra.");
            recommendations.add("Kỹ thuật viên cần hoàn thành đầy đủ các tiêu chí bắt buộc trước khi nghiệm thu.");
        } else if (!actualMissingEvidence.isEmpty()) {
            riskLevel = InspectionRiskLevel.MEDIUM;
            suggestedDecision = InspectionSuggestedDecision.MANUAL_REVIEW;
            issues.addAll(actualMissingEvidence);
            recommendations.add("Bổ sung hình ảnh minh chứng để Manager đối chiếu trước khi phê duyệt.");
        } else {
            riskLevel = InspectionRiskLevel.LOW;
            suggestedDecision = InspectionSuggestedDecision.PASS;
            recommendations.add("Đủ điều kiện trình Manager xem xét phê duyệt nghiệm thu.");
        }

        String summary = String.format(
                "Hoàn thành %d%% (%d đạt, %d không đạt, %d chưa kiểm tra). Đề xuất: %s.",
                actualCompletionPct, actualPassed.size(), actualFailed.size(), actualPending.size(), suggestedDecision.name());

        String overallAssessment = String.format(
                "Công việc '%s' (Mã: %s) đã thực hiện kiểm tra %d/%d hạng mục checklist. "
                        + "Số hạng mục đạt: %d; không đạt: %d; thiếu minh chứng: %d.",
                req.getTitle(), req.getRequestCode(),
                items.size() - actualPending.size(), items.size(),
                actualPassed.size(), actualFailed.size(), actualMissingEvidence.size());

        String recordTitle = "Biên bản nghiệm thu: " + req.getTitle();
        String recordContent = buildDefaultRecordContent(req, items, overallAssessment, recommendations, suggestedDecision);

        return new AiAnalysisBundle(
                overallAssessment,
                actualCompletionPct,
                actualPassed,
                actualFailed,
                actualMissingEvidence,
                riskLevel,
                issues,
                recommendations,
                suggestedDecision,
                truncate(summary, 1000),
                truncate(recordTitle, 250),
                recordContent,
                false,
                "RULE_BASED_FALLBACK",
                truncate(fallbackReason, 500)
        );
    }

    private String buildDefaultRecordContent(
            InspectionRequest req,
            List<InspectionChecklistItem> items,
            String overallAssessment,
            List<String> recommendations,
            InspectionSuggestedDecision decision) {
        StringBuilder sb = new StringBuilder();
        sb.append("CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM\nBIÊN BẢN KIỂM TRA & NGHIỆM THU CÔNG VIỆC\n\n");
        sb.append("1. Mã yêu cầu: ").append(req.getRequestCode()).append(" (Lần kiểm tra: ").append(req.getReworkRound()).append(")\n");
        sb.append("2. Tên công việc: ").append(req.getTitle()).append("\n");
        sb.append("3. Vị trí / Thiết bị: ")
          .append(req.getLocationDetail() != null ? req.getLocationDetail() : "Khu vực tòa nhà")
          .append(req.getAsset() != null ? " | Thiết bị: " + req.getAsset().getCode() + " - " + req.getAsset().getName() : "")
          .append("\n");
        sb.append("4. Kỹ thuật viên thực hiện: ").append(req.getAssignedTechnician().getFullName()).append("\n");
        sb.append("5. Nội dung đã thực hiện: ").append(req.getExecutionSummary()).append("\n\n");
        sb.append("6. Kết quả kiểm tra chi tiết:\n");
        for (InspectionChecklistItem item : items) {
            sb.append(String.format("   - %s: %s%s\n",
                    item.getCriteriaName(),
                    item.getResult().name(),
                    item.getNote() != null && !item.getNote().isBlank() ? " (" + item.getNote() + ")" : ""));
        }
        sb.append("\n7. Nhận xét tổng thể: ").append(overallAssessment).append("\n");
        sb.append("8. Kiến nghị xử lý: ").append(recommendations.isEmpty() ? "Không có" : String.join("; ", recommendations)).append("\n");
        sb.append("9. Đề xuất của AI Agent: ").append(decision.name()).append("\n");
        return sb.toString();
    }

    private List<String> computeMissingEvidence(InspectionRequest req, List<InspectionChecklistItem> items) {
        List<String> missing = new ArrayList<>();
        boolean hasRequestImages = req.getEvidenceImagesJson() != null
                && !req.getEvidenceImagesJson().isBlank()
                && !req.getEvidenceImagesJson().equals("[]");
        if (!hasRequestImages) {
            missing.add("Yêu cầu nghiệm thu chưa có hình ảnh minh chứng tổng quan sau khi hoàn thành.");
        }
        for (InspectionChecklistItem item : items) {
            if (item.getResult() == ChecklistItemResult.FAIL
                    && (item.getEvidenceImageUrl() == null || item.getEvidenceImageUrl().isBlank())) {
                missing.add("Hạng mục không đạt '" + item.getCriteriaName() + "' chưa có ảnh minh chứng lỗi.");
            }
        }
        return missing;
    }

    private List<GeneratedChecklistItem> fallbackChecklistForWorkType(InspectionWorkType workType) {
        return switch (workType) {
            case LIGHTING_REPAIR -> List.of(
                    new GeneratedChecklistItem("Kiểm tra độ sáng và khả năng bật/tắt đèn", "Toàn bộ đèn khu vực sửa chữa sáng ổn định, không nhấp nháy", true, "Kiểm tra lại chấn lưu/driver hoặc thay thế bóng đèn lỗi.", false),
                    new GeneratedChecklistItem("Kiểm tra công tắc, CB và bộ điều khiển", "Công tắc và aptomat đóng ngắt dứt khoát, đúng line khu vực", true, "Siết lại đầu nối công tắc hoặc thay CB đạt chuẩn.", false),
                    new GeneratedChecklistItem("Kiểm tra dây dẫn và các mối nối điện", "Dây dẫn bọc cách điện kín, không hở lõi hay phát nhiệt bất thường", true, "Bọc lại cách điện bằng băng keo chuyên dụng / domino.", false),
                    new GeneratedChecklistItem("Kiểm tra tình trạng lắp đặt cơ khí", "Đèn và máng đèn cố định chắc chắn, cân đối thẩm mỹ", true, "Gia cố lại vít treo và khung đỡ đèn.", false),
                    new GeneratedChecklistItem("Kiểm tra an toàn điện & vệ sinh khu vực", "Không rò điện, thu dọn vật tư thừa sau hoàn thành", true, "Đo kiểm cách điện và vệ sinh sạch sẽ khu vực thi công.", false)
            );
            case ELECTRICAL_MAINTENANCE -> List.of(
                    new GeneratedChecklistItem("Kiểm tra điện áp và dòng tải các pha", "Điện áp định mức ổn định trong ngưỡng cho phép, cân bằng pha", true, "Điều chỉnh phân bổ tải giữa các pha.", false),
                    new GeneratedChecklistItem("Kiểm tra tiếp xúc đầu cos và nhiệt độ tủ điện", "Không có điểm phát nhiệt bất thường tại aptomat và thanh cái", true, "Siết lại lực bu-lông đầu cos và vệ sinh tiếp điểm.", false),
                    new GeneratedChecklistItem("Kiểm tra hệ thống tiếp địa và chống rò (ELCB/RCCB)", "Thiết bị bảo vệ tác động chính xác khi test nút thử", true, "Kiểm tra lại dây tiếp địa hoặc thay thế ELCB hỏng.", false),
                    new GeneratedChecklistItem("Kiểm tra nhãn sơ đồ mạch và khóa tủ điện", "Nhãn cảnh báo rõ ràng, cửa tủ đóng kín an toàn", true, "Bổ sung nhãn đánh dấu line và khóa tủ.", false)
            );
            case VENTILATION_REPAIR, HVAC_REPAIR -> List.of(
                    new GeneratedChecklistItem("Kiểm tra lưu lượng gió và độ ồn vận hành", "Quạt/AHU chạy êm, không rung lắc hay tiếng ồn cơ khí bất thường", true, "Cân chỉnh lại dây curoa, bạc đạn hoặc cánh quạt.", false),
                    new GeneratedChecklistItem("Kiểm tra nhiệt độ và thông số vận hành", "Nhiệt độ cấp/hồi đạt ngưỡng thiết kế, không báo lỗi cảm biến", true, "Hiệu chỉnh cảm biến hoặc kiểm tra van điều khiển.", false),
                    new GeneratedChecklistItem("Kiểm tra vệ sinh lưới lọc và đường ống gió", "Lưới lọc sạch, ống gió kín không rò rỉ khí", true, "Vệ sinh lại lưới lọc và dán kín khớp nối ống gió.", false),
                    new GeneratedChecklistItem("Kiểm tra an toàn điện và tủ điều khiển", "Rơ-le bảo vệ và dây tín hiệu đấu nối chắc chắn", true, "Kiểm tra lại mạch điều khiển và tiếp địa vỏ máy.", false)
            );
            case PLUMBING_MAINTENANCE -> List.of(
                    new GeneratedChecklistItem("Kiểm tra áp lực nước và lưu lượng bơm", "Áp lực đường ống ổn định, không tụt áp khi vận hành", true, "Kiểm tra lại van một chiều và phớt bơm.", false),
                    new GeneratedChecklistItem("Kiểm tra độ kín khít các khớp nối và van khóa", "Không rò rỉ nước tại mặt bích, co nối và thân van", true, "Thay gioăng cao su và siết lại khớp nối.", false),
                    new GeneratedChecklistItem("Kiểm tra thoát nước và vệ sinh sàn khu vực", "Thoát nước thông suốt, sàn khô ráo an toàn", true, "Thông tắc đường thoát và lau khô khu vực.", false)
            );
            default -> List.of(
                    new GeneratedChecklistItem("Kiểm tra chức năng hoạt động chính sau sửa chữa", "Thiết bị/hạng mục hoạt động đúng công năng thiết kế", true, "Kiểm tra lại quy trình sửa chữa hạng mục chính.", false),
                    new GeneratedChecklistItem("Kiểm tra độ bền cơ khí và lắp đặt", "Các chi tiết lắp đặt chắc chắn, đúng vị trí kỹ thuật", true, "Gia cố lại các điểm lắp đặt chưa chắc chắn.", false),
                    new GeneratedChecklistItem("Kiểm tra an toàn lao động và PCCC", "Đảm bảo an toàn điện, cháy nổ và lối đi thông thoáng", true, "Khắc phục ngay các nguy cơ mất an toàn.", false),
                    new GeneratedChecklistItem("Kiểm tra vệ sinh khu vực sau hoàn thành", "Thu dọn sạch sẽ vật tư thừa và rác thải kỹ thuật", false, "Vệ sinh lại khu vực trước khi bàn giao.", false)
            );
        };
    }

    private InspectionRiskLevel parseRiskLevel(String val) {
        try {
            return InspectionRiskLevel.valueOf(val.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            return InspectionRiskLevel.MEDIUM;
        }
    }

    private InspectionSuggestedDecision parseSuggestedDecision(String val) {
        try {
            return InspectionSuggestedDecision.valueOf(val.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            return InspectionSuggestedDecision.MANUAL_REVIEW;
        }
    }

    private List<String> readStringArray(JsonNode node) {
        if (node == null || !node.isArray()) return List.of();
        List<String> list = new ArrayList<>();
        for (JsonNode n : node) {
            String t = n.asText("").trim();
            if (!t.isBlank()) list.add(t);
        }
        return list;
    }

    private String stripCodeFence(String text) {
        String t = text.trim();
        if (t.startsWith("```")) {
            int idx = t.indexOf('\n');
            if (idx > 0) t = t.substring(idx + 1);
            if (t.endsWith("```")) t = t.substring(0, t.length() - 3);
        }
        return t.trim();
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }
}
