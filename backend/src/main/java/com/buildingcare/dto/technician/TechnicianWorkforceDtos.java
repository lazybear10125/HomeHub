package com.buildingcare.dto.technician;

import com.buildingcare.entity.enums.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public final class TechnicianWorkforceDtos {
    private TechnicianWorkforceDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeamDto {
        private Long id;
        private String code;
        private String name;
        private TechnicianSpecialty specialty;
        private String description;
        private Long leadTechnicianId;
        private String leadTechnicianName;
        private int memberCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TechnicianSummaryDto {
        private Long userId;
        private String employeeCode;
        private String fullName;
        private String username;
        private String phone;
        private String email;
        private TechnicianSpecialty primarySpecialty;
        private List<String> skills;
        private Long teamId;
        private String teamName;
        private TechnicianWorkStatus workStatus;
        private TechnicianShift shift;
        private int maxConcurrentTasks;
        private long pendingAcceptanceCount;
        private long inProgressCount;
        private long pendingInspectionCount;
        private long completedCount;
        private long overdueCount;
        private long activeTaskCount;
        private boolean overloaded;
        private String workloadWarning;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeamOverviewResponse {
        private long totalTechnicians;
        private long availableCount;
        private long unavailableCount;
        private long totalActiveTasks;
        private long unassignedComplaintsCount;
        private long overdueTasksCount;
        private long pendingInspectionCount;
        private List<TechnicianSummaryDto> technicians;
        private List<TeamDto> teams;
    }

    @Data
    public static class UpdateTechnicianProfileRequest {
        @NotNull
        private TechnicianSpecialty primarySpecialty;
        private Long teamId;
        private List<String> skills;
        @NotNull
        private TechnicianWorkStatus workStatus;
        @NotNull
        private TechnicianShift shift;
        @Min(1)
        @Max(20)
        private int maxConcurrentTasks = 5;
        @Size(max = 500)
        private String note;
    }

    @Data
    public static class RecommendTechniciansRequest {
        private TechnicianSpecialty requiredSpecialty;
        private ComplaintPriority priority;
        private LocalDateTime dueDate;
        private Long teamId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TechnicianRecommendationDto {
        private Long userId;
        private String employeeCode;
        private String fullName;
        private TechnicianSpecialty primarySpecialty;
        private List<String> skills;
        private String teamName;
        private TechnicianWorkStatus workStatus;
        private TechnicianShift shift;
        private long activeTaskCount;
        private long overdueCount;
        private int totalScore;
        private int skillScore;
        private int workloadScore;
        private int availabilityScore;
        private int deadlineScore;
        private List<String> warnings;
        private boolean recommended;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecommendationResponse {
        private List<TechnicianRecommendationDto> candidates;
        private List<String> globalWarnings;
    }

    @Data
    public static class AssignWorkOrderRequest {
        @NotNull(message = "Vui lòng chọn công việc / phản ánh cần phân công")
        private Long complaintId;

        @NotNull(message = "Vui lòng chọn kỹ thuật viên phụ trách chính")
        private Long primaryTechnicianId;

        private List<Long> supportTechnicianIds;
        private Long teamId;
        private LocalDateTime dueDate;
        private ComplaintPriority priority;
        @Size(max = 500)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KanbanItemDto {
        private String sourceType; // COMPLAINT, INSPECTION
        private Long sourceId;
        private Long assignmentId;
        private Long linkedInspectionId;
        private String code;
        private String title;
        private String workTypeLabel;
        private String areaFloorLabel;
        private String assetLabel;
        private ComplaintPriority priority;
        private LocalDateTime dueDate;
        private boolean overdue;
        private String assignedByName;
        private String primaryTechnicianName;
        private List<String> participantNames;
        private TechnicianTaskStage stage;
        private String rawStatus;
        private String initialCondition;
        private String repairLog;
        private String materialsUsed;
        private String beforeImageUrl;
        private String afterImageUrl;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KanbanBoardResponse {
        private long totalTasks;
        private long pendingAcceptanceCount;
        private long inProgressCount;
        private long pendingInspectionCount;
        private long completedCount;
        private long overdueCount;
        private List<KanbanItemDto> items;
    }

    @Data
    public static class UpdateKanbanStageRequest {
        @NotNull(message = "Trạng thái mục tiêu không được để trống")
        private TechnicianTaskStage targetStage;

        @Size(max = 500)
        private String initialCondition;

        @Size(max = 1000)
        private String repairLog;

        @Size(max = 500)
        private String materialsUsed;

        @Size(max = 500)
        private String beforeImageUrl;

        @Size(max = 500)
        private String afterImageUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssignmentLogDto {
        private Long id;
        private String technicianName;
        private String teamName;
        private boolean primaryAssignee;
        private String action;
        private String assignedByName;
        private String note;
        private LocalDateTime createdAt;
    }
}
