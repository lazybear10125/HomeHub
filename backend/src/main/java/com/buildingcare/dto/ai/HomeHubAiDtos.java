package com.buildingcare.dto.ai;

import com.buildingcare.entity.enums.ComplaintPriority;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

public final class HomeHubAiDtos {
    private HomeHubAiDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssistantStatusResponse {
        private boolean enabled;
        private boolean available;
        private String model;
        private int maxMessageLength;
        private int maxHistoryMessages;
        private String roleScopeLabel;
    }

    @Data
    public static class AssistantAskRequest {
        @NotBlank(message = "Nội dung câu hỏi không được để trống")
        @Size(max = 2000, message = "Nội dung câu hỏi vượt quá độ dài cho phép")
        private String question;

        @Valid
        private List<AiComplaintDtos.ChatMessageDto> history;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssistantAskResponse {
        private String answer;
        private List<String> suggestedNextSteps;
        private List<String> referencedTopics;
        private String roleScopeLabel;
        private String aiLabel;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComplaintAnalysisResponse {
        private Long complaintId;
        private String complaintCode;
        private String categoryClassification;
        private String suggestedCategoryCode;
        private ComplaintPriority suggestedPriority;
        private String priorityReason;
        private String summary;
        private String suggestedResolution;
        private String suggestedResidentReply;
        private String safetyWarning;
        private String aiLabel;
    }
}
