package com.buildingcare.dto.hvac;

import com.buildingcare.entity.enums.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class HvacDtos {
    private HvacDtos() {}

    @Data
    public static class EquipmentRequest {
        @NotBlank(message = "Mã thiết bị không được để trống")
        @Size(max = 40, message = "Mã thiết bị tối đa 40 ký tự")
        @Pattern(regexp = "^[A-Za-z0-9_-]{2,40}$", message = "Mã thiết bị chỉ gồm chữ cái, số, '-' hoặc '_'")
        private String equipmentCode;

        @NotBlank(message = "Tên thiết bị không được để trống")
        @Size(max = 150)
        private String name;

        @NotNull(message = "Loại thiết bị không được để trống")
        private HvacEquipmentType equipmentType;

        @Size(max = 100)
        private String manufacturer;

        @Size(max = 100)
        private String model;

        @Size(max = 100)
        private String serialNumber;

        @Size(max = 120)
        private String buildingName;

        @Size(max = 150)
        private String location;

        private Integer floor;

        @Size(max = 120)
        private String zone;

        @Size(max = 80)
        private String ratedCapacity;

        private LocalDate installationDate;
        private LocalDate warrantyExpiryDate;
        private HvacOperatingStatus operatingStatus;

        @Size(max = 40)
        private String maintenanceStatus;

        private Long assignedTechnicianId;

        @Size(max = 600)
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentResponse {
        private Long id;
        private String equipmentCode;
        private String name;
        private HvacEquipmentType equipmentType;
        private String manufacturer;
        private String model;
        private String serialNumber;
        private String buildingName;
        private String location;
        private Integer floor;
        private String zone;
        private String ratedCapacity;
        private LocalDate installationDate;
        private LocalDate warrantyExpiryDate;
        private HvacOperatingStatus operatingStatus;
        private String maintenanceStatus;
        private Long assignedTechnicianId;
        private String assignedTechnicianName;
        private String description;
        private BigDecimal latestTemperature;
        private BigDecimal latestEnergy;
        private LocalDate nextMaintenanceDate;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentDetailResponse {
        private EquipmentResponse equipment;
        private List<SensorDataResponse> sensorHistory;
        private List<MaintenancePlanResponse> maintenancePlans;
        private List<MaintenanceHistoryResponse> maintenanceHistory;
        private List<AnomalyResponse> anomalies;
        private List<AiRecommendationResponse> recommendations;
        private List<OperationHistoryResponse> operationHistory;
    }

    @Data
    public static class MaintenancePlanRequest {
        @NotNull(message = "Thiết bị không được để trống")
        private Long equipmentId;

        private Long assignedTechnicianId;

        @NotNull(message = "Loại bảo trì không được để trống")
        private HvacMaintenanceType maintenanceType;

        @NotNull(message = "Ngày dự kiến không được để trống")
        private LocalDate scheduledDate;

        private HvacMaintenanceStatus status;
        private HvacMaintenancePriority priority;

        @NotBlank(message = "Mô tả bảo trì không được để trống")
        @Size(max = 500)
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MaintenancePlanResponse {
        private Long id;
        private Long equipmentId;
        private String equipmentCode;
        private String equipmentName;
        private Long assignedTechnicianId;
        private String assignedTechnicianName;
        private HvacMaintenanceType maintenanceType;
        private LocalDate scheduledDate;
        private HvacMaintenanceStatus status;
        private HvacMaintenancePriority priority;
        private String description;
        private String createdByName;
        private boolean dueSoon;
        private boolean overdue;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    public static class RecordMaintenanceResultRequest {
        @NotNull(message = "Thiết bị không được để trống")
        private Long equipmentId;

        private Long planId;
        private Long technicianId;

        @NotBlank(message = "Mô tả công việc không được để trống")
        @Size(max = 500)
        private String description;

        @NotBlank(message = "Kết quả bảo trì không được để trống")
        private String result; // COMPLETED, PARTIAL, ISSUE_FOUND

        @DecimalMin(value = "0.0", message = "Chi phí mô phỏng không được âm")
        private BigDecimal cost;

        @Min(value = 1, message = "Thời lượng tối thiểu 1 phút")
        private Integer duration;

        private String notes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MaintenanceHistoryResponse {
        private Long id;
        private Long equipmentId;
        private String equipmentCode;
        private String equipmentName;
        private Long technicianId;
        private String technicianName;
        private Long planId;
        private LocalDateTime maintenanceDate;
        private String description;
        private String result;
        private BigDecimal cost;
        private Integer duration;
        private String notes;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SensorDataResponse {
        private Long id;
        private Long equipmentId;
        private String equipmentCode;
        private BigDecimal temperature;
        private BigDecimal humidity;
        private Integer co2;
        private Integer occupancy;
        private BigDecimal outdoorTemperature;
        private BigDecimal outdoorHumidity;
        private Integer airQualityIndex;
        private BigDecimal energyConsumption;
        private BigDecimal coolingLoad;
        private BigDecimal targetTemperature;
        private HvacOperatingMode operatingMode;
        private HvacOperatingStatus operatingStatus;
        private LocalDateTime recordedAt;
    }

    @Data
    public static class ConfigurationUpdateRequest {
        @NotNull(message = "Chế độ vận hành không được để trống")
        private HvacOperatingMode operatingMode;

        @NotNull(message = "Nhiệt độ mục tiêu không được để trống")
        private BigDecimal targetTemperature;

        @NotNull(message = "Mức quạt không được để trống")
        private HvacLevel fanLevel;

        @NotNull(message = "Mức thông gió không được để trống")
        private HvacLevel ventilationLevel;

        @Size(max = 200)
        private String operatingSchedule;

        private HvacControlMode controlMode;

        // Safety Rules limits (optional for manager, configurable by admin)
        private BigDecimal minTargetTemp;
        private BigDecimal maxTargetTemp;
        private BigDecimal maxHumidity;
        private Integer maxCo2;
        private HvacLevel maxFanLevel;
        private String allowedOperatingModes;
        private String allowedStartHour;
        private String allowedEndHour;
        private BigDecimal maxEnergyConsumption;
        private Integer aiDecisionIntervalSeconds;
        private Integer sensorRetentionHours;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConfigurationResponse {
        private Long id;
        private Long simulationId;
        private HvacOperatingMode operatingMode;
        private BigDecimal targetTemperature;
        private HvacLevel fanLevel;
        private HvacLevel ventilationLevel;
        private String operatingSchedule;
        private HvacControlMode controlMode;
        private BigDecimal minTargetTemp;
        private BigDecimal maxTargetTemp;
        private BigDecimal maxHumidity;
        private Integer maxCo2;
        private HvacLevel maxFanLevel;
        private String allowedOperatingModes;
        private String allowedStartHour;
        private String allowedEndHour;
        private BigDecimal maxEnergyConsumption;
        private Integer aiDecisionIntervalSeconds;
        private Integer sensorRetentionHours;
        private LocalDateTime updatedAt;
    }

    @Data
    public static class SimulationSpeedRequest {
        @NotNull
        @Min(1)
        @Max(10)
        private Integer speed;
    }

    @Data
    public static class SimulationScenarioRequest {
        @NotNull
        private HvacScenario scenario;
    }

    @Data
    public static class AiModeRequest {
        @NotNull
        private HvacControlMode controlMode;
    }

    @Data
    public static class ScheduleRequest {
        @NotBlank(message = "Tên lịch không được để trống")
        @Size(max = 120)
        private String scheduleName;

        @NotBlank(message = "Ngày trong tuần không được để trống")
        private String dayOfWeek;

        @NotNull(message = "Giờ bắt đầu không được để trống")
        private LocalTime startTime;

        @NotNull(message = "Giờ kết thúc không được để trống")
        private LocalTime endTime;

        @NotNull(message = "Chế độ vận hành không được để trống")
        private HvacOperatingMode operatingMode;

        @NotNull(message = "Nhiệt độ mục tiêu không được để trống")
        private BigDecimal targetTemperature;

        private boolean holiday;
        private Boolean enabled;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScheduleResponse {
        private Long id;
        private String scheduleName;
        private String dayOfWeek;
        private LocalTime startTime;
        private LocalTime endTime;
        private HvacOperatingMode operatingMode;
        private BigDecimal targetTemperature;
        private boolean holiday;
        private boolean enabled;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiRecommendationResponse {
        private Long id;
        private String recommendationType;
        private String sourceEngine;
        private HvacOperatingMode recommendedMode;
        private BigDecimal targetTemperature;
        private HvacLevel fanLevel;
        private HvacLevel ventilationLevel;
        private String scheduleStartTime;
        private String scheduleEndTime;
        private BigDecimal estimatedEnergyConsumption;
        private String optimizationObjective;
        private String explanation;
        private BigDecimal confidence;
        private HvacRecommendationStatus status;
        private String safetyNote;
        private LocalDateTime createdAt;
        private LocalDateTime appliedAt;
    }

    @Data
    public static class ApplyAiRecommendationRequest {
        private Long recommendationId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiAnalyzeResponse {
        private boolean comfortHot;
        private boolean comfortCold;
        private boolean highHumidity;
        private boolean poorAirQuality;
        private boolean highOccupancyImpact;
        private boolean energyInefficient;
        private boolean anomalyDetected;
        private String summary;
        private List<String> findings;
        private String suggestedAction;
        private String sourceEngine;
        private boolean aiDegraded;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnomalyResponse {
        private Long id;
        private Long equipmentId;
        private String equipmentCode;
        private String equipmentName;
        private String anomalyType;
        private HvacAnomalySeverity severity;
        private String description;
        private String recommendation;
        private HvacAnomalyStatus status;
        private LocalDateTime detectedAt;
        private LocalDateTime resolvedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OperationHistoryResponse {
        private Long id;
        private String configurationSnapshot;
        private String decisionSource;
        private String explanation;
        private String actorUsername;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SimulationStateResponse {
        private Long id;
        private HvacScenario scenario;
        private HvacSimulationStatus simulationStatus;
        private Integer simulationSpeed;
        private LocalDateTime currentTime;
        private Long tickCount;
        private boolean aiDegraded;
        private String aiStatusMessage;
        private ConfigurationResponse configuration;
        private SensorDataResponse latestSensor;
        private AiRecommendationResponse latestRecommendation;
    }

    @Data
    public static class TechnicianStatusUpdateRequest {
        @NotNull(message = "Trạng thái vận hành không được để trống")
        private HvacOperatingStatus operatingStatus;

        @Size(max = 400)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EnergyPeriodPoint {
        private String label;
        private BigDecimal energyKwh;
        private BigDecimal baselineEnergyKwh;
        private BigDecimal estimatedSavedKwh;
        private long sampleCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ManagerAnalyticsResponse {
        private String period;
        private BigDecimal dailyEnergyKwh;
        private BigDecimal weeklyEnergyKwh;
        private BigDecimal monthlyEnergyKwh;
        private List<EnergyPeriodPoint> energySeries;
        private long aiTotalRecommendations;
        private long aiAppliedRecommendations;
        private long aiRejectedRecommendations;
        private BigDecimal aiOptimizationEfficiencyPct;
        private BigDecimal estimatedEnergySavedKwh;
        private String energySavingsNote;
        private String airQualityLabel;
        private List<AnomalyResponse> recentAnomalies;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardResponse {
        private long totalEquipment;
        private long runningEquipment;
        private long stoppedEquipment;
        private long warningEquipment;
        private long faultEquipment;
        private long maintenanceEquipment;
        private long openAnomaliesCount;
        private long upcomingMaintenanceCount;
        private String energyPeriod;
        private BigDecimal dailyEnergyKwh;
        private BigDecimal weeklyEnergyKwh;
        private BigDecimal monthlyEnergyKwh;
        private List<EnergyPeriodPoint> energySeries;
        private long aiTotalRecommendations;
        private long aiAppliedRecommendations;
        private long aiRejectedRecommendations;
        private BigDecimal aiOptimizationEfficiencyPct;
        private BigDecimal estimatedEnergySavedKwh;
        private String energySavingsNote;
        private String airQualityLabel;
        private SimulationStateResponse simulationState;
        private List<SensorDataResponse> sensorHistory;
        private List<AiRecommendationResponse> recentRecommendations;
        private List<AnomalyResponse> openAnomalies;
        private List<AnomalyResponse> recentAnomalies;
        private List<OperationHistoryResponse> recentOperations;
    }
}
