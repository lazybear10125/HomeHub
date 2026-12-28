package com.buildingcare.dto.inspection;

import com.buildingcare.entity.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public final class InspectionDtos {
    private InspectionDtos() {}

    @Data
    public static class CreateInspectionRequest {
        @NotBlank(message = "Tên công việc kiểm tra không được để trống")
        @Size(max = 200)
        private String title;

        @NotNull(message = "Loại công việc không được để trống")
        private InspectionWorkType workType;

        private Long assetId;
        private Long complaintId;
        private Long maintenanceScheduleId;
        private Long floorId;

        @Size(max = 200)
        private String locationDetail;

        private Long assignedTechnicianId;
        private LocalDateTime workCompletedAt;

        @NotBlank(message = "Mô tả kết quả thực hiện không được để trống")
        @Size(max = 2000)
        private String executionSummary;

        private List<String> evidenceImages;
        private boolean autoGenerateChecklist = true;
    }

    @Data
    public static class UpdateInspectionRequest {
        @NotBlank(message = "Tên công việc kiểm tra không được để trống")
        @Size(max = 200)
        private String title;

        @NotNull(message = "Loại công việc không được để trống")
        private InspectionWorkType workType;

        private Long assetId;
        private Long complaintId;
        private Long maintenanceScheduleId;
        private Long floorId;

        @Size(max = 200)
        private String locationDetail;

        private LocalDateTime workCompletedAt;

        @NotBlank(message = "Mô tả kết quả thực hiện không được để trống")
        @Size(max = 2000)
        private String executionSummary;

        private List<String> evidenceImages;
    }

    @Data
    public static class GenerateChecklistRequest {
        private boolean replaceExisting = true;
        @Valid
        private List<ChecklistItemInput> customItems;
    }

    @Data
    public static class ChecklistItemInput {
        private Long id;

        @NotBlank(message = "Tên tiêu chí không được để trống")
        @Size(max = 250)
        private String criteriaName;

        @NotBlank(message = "Mô tả yêu cầu không được để trống")
        @Size(max = 1000)
        private String requirementDescription;

        private boolean mandatory = true;

        @Size(max = 500)
        private String remediationSuggestion;
    }

    @Data
    public static class ChecklistResultUpdateRequest {
        @Valid
        @NotNull(message = "Danh sách kết quả checklist không được để trống")
        private List<ChecklistResultItemInput> items;
    }

    @Data
    public static class ChecklistResultItemInput {
        @NotNull(message = "ID tiêu chí không được để trống")
        private Long itemId;

        @NotNull(message = "Kết quả kiểm tra không được để trống")
        private ChecklistItemResult result;

        @Size(max = 1000)
        private String note;

        @Size(max = 500)
        private String evidenceImageUrl;
    }

    @Data
    public static class UpdateAcceptanceRecordRequest {
        @NotBlank(message = "Tiêu đề biên bản không được để trống")
        @Size(max = 250)
        private String title;

        @NotBlank(message = "Nội dung biên bản không được để trống")
        private String content;

        @Size(max = 1000)
        private String managerNote;
    }

    @Data
    public static class ManagerDecisionRequest {
        @Size(max = 1000)
        private String note;
    }

    @Data
    public static class ReworkDecisionRequest {
        @NotBlank(message = "Vui lòng nhập nội dung cần khắc phục và kiểm tra lại")
        @Size(max = 1000)
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChecklistItemResponse {
        private Long id;
        private int itemOrder;
        private String criteriaName;
        private String requirementDescription;
        private boolean mandatory;
        private ChecklistItemResult result;
        private String note;
        private String evidenceImageUrl;
        private String remediationSuggestion;
        private boolean aiGenerated;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiAnalysisResponse {
        private Long id;
        private int roundNumber;
        private String overallAssessment;
        private int completionPercentage;
        private List<String> passedItems;
        private List<String> failedItems;
        private List<String> missingEvidence;
        private InspectionRiskLevel riskLevel;
        private List<String> issues;
        private List<String> recommendations;
        private InspectionSuggestedDecision suggestedDecision;
        private String summary;
        private boolean aiGenerated;
        private String modelName;
        private String fallbackReason;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AcceptanceRecordResponse {
        private Long id;
        private String recordCode;
        private int roundNumber;
        private String title;
        private String content;
        private String aiOverallComment;
        private String aiRecommendations;
        private InspectionSuggestedDecision aiSuggestedDecision;
        private String decision;
        private String managerNote;
        private String preparedByName;
        private String approvedByName;
        private LocalDateTime approvedAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HistoryResponse {
        private Long id;
        private int roundNumber;
        private String action;
        private InspectionStatus fromStatus;
        private InspectionStatus toStatus;
        private String actorName;
        private String note;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InspectionResponse {
        private Long id;
        private String requestCode;
        private String title;
        private InspectionWorkType workType;
        private Long assetId;
        private String assetCode;
        private String assetName;
        private Long complaintId;
        private String complaintCode;
        private Long maintenanceScheduleId;
        private String maintenanceScheduleTitle;
        private Long floorId;
        private Integer floorNumber;
        private String floorName;
        private String locationDetail;
        private Long assignedTechnicianId;
        private String assignedTechnicianName;
        private Long inspectorId;
        private String inspectorName;
        private LocalDateTime workCompletedAt;
        private LocalDateTime requestedAt;
        private String executionSummary;
        private List<String> evidenceImages;
        private InspectionStatus status;
        private int reworkRound;
        private String reworkReason;
        private String createdByName;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private int totalChecklistItems;
        private int completedChecklistItems;
        private int failedChecklistItems;
        private List<ChecklistItemResponse> checklistItems;
        private AiAnalysisResponse latestAiAnalysis;
        private AcceptanceRecordResponse latestAcceptanceRecord;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatisticsResponse {
        private long totalRequests;
        private long draftCount;
        private long inProgressCount;
        private long pendingApprovalCount;
        private long approvedCount;
        private long rejectedCount;
        private long needsReworkCount;
        private long aiAnalyzedCount;
    }
}
