package com.buildingcare.dto.maintenance;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class MaintenanceDtos {
    private MaintenanceDtos() {}

    @Data
    public static class AssetRequest {
        @NotBlank(message = "Mã thiết bị không được để trống")
        @Size(max = 40)
        private String code;

        @NotBlank(message = "Tên thiết bị không được để trống")
        @Size(max = 150)
        private String name;

        @NotBlank(message = "Nhóm thiết bị không được để trống")
        @Size(max = 40)
        private String category;

        private Long buildingId;

        @Size(max = 200)
        private String location;

        @Size(max = 100)
        private String serialNumber;

        @Size(max = 30)
        private String status;

        private LocalDate installedDate;

        @Size(max = 500)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssetResponse {
        private Long id;
        private String code;
        private String name;
        private String category;
        private Long buildingId;
        private String buildingName;
        private String location;
        private String serialNumber;
        private String status;
        private LocalDate installedDate;
        private String note;
    }

    @Data
    public static class ScheduleRequest {
        @NotNull(message = "Thiết bị không được để trống")
        private Long assetId;

        @NotBlank(message = "Tiêu đề lịch bảo trì không được để trống")
        @Size(max = 180)
        private String title;

        @Size(max = 500)
        private String description;

        @NotNull(message = "Chu kỳ bảo trì (ngày) không được để trống")
        @Min(value = 1, message = "Chu kỳ tối thiểu 1 ngày")
        @Max(value = 3650, message = "Chu kỳ tối đa 3650 ngày")
        private Integer frequencyDays;

        @NotNull(message = "Ngày bảo trì kế tiếp không được để trống")
        private LocalDate nextDueDate;

        private Long assignedTechnicianId;
        private Boolean active;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScheduleResponse {
        private Long id;
        private Long assetId;
        private String assetCode;
        private String assetName;
        private String assetLocation;
        private String title;
        private String description;
        private Integer frequencyDays;
        private LocalDate nextDueDate;
        private Long assignedTechnicianId;
        private String assignedTechnicianName;
        private boolean active;
        private boolean overdue;
        private LocalDateTime lastCompletedAt;
    }

    @Data
    public static class LogRequest {
        @NotNull(message = "Thiết bị không được để trống")
        private Long assetId;

        private Long scheduleId;

        @NotBlank(message = "Kết quả bảo trì không được để trống")
        @Size(max = 30)
        private String result; // COMPLETED | ISSUE_FOUND

        @DecimalMin(value = "0.0", message = "Chi phí không được âm")
        private BigDecimal cost;

        @NotBlank(message = "Nội dung thực hiện không được để trống")
        @Size(max = 1000)
        private String summary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogResponse {
        private Long id;
        private Long assetId;
        private String assetCode;
        private String assetName;
        private Long scheduleId;
        private String scheduleTitle;
        private Long performedByUserId;
        private String performedByName;
        private LocalDateTime performedAt;
        private String result;
        private BigDecimal cost;
        private String summary;
    }
}
