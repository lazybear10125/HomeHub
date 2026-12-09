package com.buildingcare.dto.ai;

import com.buildingcare.dto.complaint.ComplaintDtos;
import com.buildingcare.entity.enums.ComplaintPriority;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

public final class AiComplaintDtos {
    private AiComplaintDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusResponse {
        private boolean enabled;
        private boolean available;
        private int maxMessageLength;
        private int maxHistoryMessages;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatMessageDto {
        @NotBlank
        @Size(max = 20)
        private String role;

        @NotBlank
        @Size(max = 2000)
        private String content;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DraftStateDto {
        private Long apartmentId;
        private Long categoryId;
        private String categoryCode;
        private String categoryName;
        private String title;
        private String description;
        private String locationDetail;
        private ComplaintPriority prioritySuggestion;
        private String suggestedDepartment;
        private String aiSummary;
        private Double confidence;
    }

    @Data
    public static class ChatRequest {
        @Size(max = 64)
        private String conversationId;

        @NotBlank(message = "Nội dung tin nhắn không được để trống")
        @Size(max = 2000, message = "Tin nhắn vượt quá độ dài cho phép")
        private String message;

        @Valid
        private List<ChatMessageDto> history;

        private DraftStateDto currentDraft;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatResponse {
        private String assistantMessage;
        private DraftStateDto draft;
        private List<String> missingInformation;
        private boolean needsFollowUp;
        private boolean readyForReview;
        private String safetyWarning;
        private String aiSuggestedLabel;
    }

    @Data
    public static class ConfirmAiComplaintRequest {
        @NotBlank(message = "Mã xác nhận yêu cầu không được để trống")
        @Size(max = 64)
        private String clientRequestId;

        @NotNull(message = "Căn hộ không được để trống")
        private Long apartmentId;

        @NotNull(message = "Danh mục phản ánh không được để trống")
        private Long categoryId;

        @NotBlank(message = "Tiêu đề không được để trống")
        @Size(max = 200)
        private String title;

        @NotBlank(message = "Nội dung phản ánh không được để trống")
        private String description;

        @Size(max = 255)
        private String locationDetail;

        private ComplaintPriority priority;

        @Size(max = 500)
        private String aiSummary;

        private ComplaintPriority aiSuggestedPriority;

        @Size(max = 40)
        private String aiSuggestedCategoryCode;

        @Valid
        private List<ComplaintDtos.AttachmentInput> attachments;
    }
}
