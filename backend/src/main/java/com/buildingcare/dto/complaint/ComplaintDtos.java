package com.buildingcare.dto.complaint;

import com.buildingcare.entity.enums.AttachmentStage;
import com.buildingcare.entity.enums.AssignmentStatus;
import com.buildingcare.entity.enums.ComplaintPriority;
import com.buildingcare.entity.enums.ComplaintStatus;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public final class ComplaintDtos {
    private ComplaintDtos() {}

    @Data
    public static class CreateComplaintRequest {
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

        private Long hvacEquipmentId;

        private List<AttachmentInput> attachments;
    }

    @Data
    public static class AttachmentInput {
        @NotBlank
        private String fileUrl;
        @NotBlank
        private String fileName;
        private String fileType;
        private Long fileSize;
        private AttachmentStage attachmentStage;
    }

    @Data
    public static class ConfirmComplaintRequest {
        private ComplaintPriority priority;
        private String note;
    }

    @Data
    public static class RejectComplaintRequest {
        @NotBlank(message = "Lý do từ chối không được để trống")
        @Size(max = 500)
        private String reason;
    }

    @Data
    public static class AssignTechnicianRequest {
        @NotNull(message = "Phải chọn phản ánh")
        private Long complaintId;

        @NotNull(message = "Phải chọn nhân viên kỹ thuật")
        private Long technicianId;

        private LocalDateTime dueDate;

        @Size(max = 500)
        private String note;
    }

    @Data
    public static class UpdateComplaintStatusRequest {
        @NotNull(message = "Trạng thái mới không được để trống")
        private ComplaintStatus status;

        @Size(max = 500)
        private String note;

        private String resolutionSummary;

        private List<AttachmentInput> attachments;
    }

    @Data
    public static class ReopenComplaintRequest {
        @NotBlank(message = "Vui lòng nhập lý do yêu cầu xử lý lại")
        @Size(max = 500)
        private String note;
    }

    @Data
    public static class CreateCommentRequest {
        @NotNull(message = "Phản ánh không được để trống")
        private Long complaintId;

        @NotBlank(message = "Nội dung bình luận không được để trống")
        private String content;
    }

    @Data
    public static class CreateRatingRequest {
        @NotNull(message = "Phản ánh không được để trống")
        private Long complaintId;

        @NotNull(message = "Số sao đánh giá không được để trống")
        @Min(value = 1, message = "Đánh giá tối thiểu 1 sao")
        @Max(value = 5, message = "Đánh giá tối đa 5 sao")
        private Integer rating;

        @Size(max = 500)
        private String feedback;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryResponse {
        private Long id;
        private String code;
        private String name;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttachmentDto {
        private Long id;
        private AttachmentStage attachmentStage;
        private String fileUrl;
        private String fileName;
        private String fileType;
        private Long fileSize;
        private String uploadedByName;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssignmentDto {
        private Long id;
        private Long complaintId;
        private String complaintCode;
        private String complaintTitle;
        private String apartmentCode;
        private String categoryName;
        private ComplaintStatus complaintStatus;
        private ComplaintPriority complaintPriority;
        private Long technicianId;
        private String technicianName;
        private String assignedByName;
        private LocalDateTime assignedAt;
        private LocalDateTime acceptedAt;
        private LocalDateTime dueDate;
        private boolean current;
        private AssignmentStatus status;
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommentDto {
        private Long id;
        private Long userId;
        private String userName;
        private List<String> userRoles;
        private String content;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusHistoryDto {
        private Long id;
        private ComplaintStatus fromStatus;
        private ComplaintStatus toStatus;
        private Long changedById;
        private String changedByName;
        private String note;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RatingDto {
        private Long id;
        private Integer rating;
        private String feedback;
        private String residentName;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComplaintResponse {
        private Long id;
        private String code;
        private Long apartmentId;
        private String apartmentCode;
        private Long residentId;
        private String residentName;
        private String residentPhone;
        private Long categoryId;
        private String categoryCode;
        private String categoryName;
        private String title;
        private String description;
        private String locationDetail;
        private ComplaintPriority priority;
        private ComplaintStatus status;
        private String rejectionReason;
        private String resolutionSummary;
        private String aiSummary;
        private ComplaintPriority aiSuggestedPriority;
        private String aiSuggestedCategoryCode;
        private LocalDateTime dueDate;
        private LocalDateTime resolvedAt;
        private LocalDateTime closedAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private Long currentTechnicianId;
        private String currentTechnicianName;
        private Long hvacEquipmentId;
        private String hvacEquipmentCode;
        private String hvacEquipmentName;
        private List<AttachmentDto> attachments;
        private List<AssignmentDto> assignments;
        private List<CommentDto> comments;
        private List<StatusHistoryDto> statusHistory;
        private RatingDto rating;
    }
}
