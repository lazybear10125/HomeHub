package com.buildingcare.dto.notification;

import com.buildingcare.entity.enums.AnnouncementTargetType;
import com.buildingcare.entity.enums.AnnouncementType;
import com.buildingcare.entity.enums.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

public final class NotificationDtos {
    private NotificationDtos() {}

    @Data
    public static class CreateAnnouncementRequest {
        @NotBlank(message = "Tiêu đề thông báo không được để trống")
        @Size(max = 200)
        private String title;

        @NotBlank(message = "Nội dung thông báo không được để trống")
        private String content;

        private AnnouncementTargetType targetType;
        private String targetRole;
        private Long targetApartmentId;
        private AnnouncementType announcementType;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnnouncementResponse {
        private Long id;
        private String title;
        private String content;
        private AnnouncementTargetType targetType;
        private String targetRole;
        private Long targetApartmentId;
        private String targetApartmentCode;
        private AnnouncementType announcementType;
        private String createdByName;
        private LocalDateTime publishedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NotificationResponse {
        private Long id;
        private String title;
        private String content;
        private NotificationType type;
        private String referenceType;
        private Long referenceId;
        private boolean read;
        private LocalDateTime readAt;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SystemSettingDto {
        private String settingKey;
        private String settingValue;
        private String description;
        private LocalDateTime updatedAt;
    }

    @Data
    public static class UpdateSettingRequest {
        @NotBlank
        private String settingValue;
    }
}
