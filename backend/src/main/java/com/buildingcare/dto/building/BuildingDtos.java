package com.buildingcare.dto.building;

import com.buildingcare.entity.enums.ApartmentStatus;
import com.buildingcare.entity.enums.RelationshipType;
import com.buildingcare.entity.enums.VehicleStatus;
import com.buildingcare.entity.enums.VehicleType;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class BuildingDtos {
    private BuildingDtos() {}

    @Data
    public static class FloorRequest {
        @NotNull(message = "Số tầng không được để trống")
        private Integer floorNumber;

        @NotBlank(message = "Tên tầng không được để trống")
        @Size(max = 80)
        private String name;

        @Size(max = 255)
        private String description;

        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FloorResponse {
        private Long id;
        private Integer floorNumber;
        private String name;
        private String description;
        private String status;
        private long apartmentCount;
    }

    @Data
    public static class ApartmentRequest {
        @NotNull(message = "Tầng không được để trống")
        private Long floorId;

        @NotBlank(message = "Mã căn hộ không được để trống")
        @Size(max = 30)
        private String apartmentCode;

        @NotNull(message = "Diện tích không được để trống")
        @DecimalMin(value = "10.0", message = "Diện tích phải lớn hơn hoặc bằng 10 m2")
        private BigDecimal area;

        @NotNull(message = "Số phòng không được để trống")
        @Min(value = 1, message = "Số phòng tối thiểu là 1")
        private Integer roomCount;

        private ApartmentStatus status;

        @Size(max = 500)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApartmentResponse {
        private Long id;
        private Long floorId;
        private Integer floorNumber;
        private String floorName;
        private String apartmentCode;
        private BigDecimal area;
        private Integer roomCount;
        private ApartmentStatus status;
        private String note;
        private int activeResidentCount;
        private List<ResidencyItemDto> activeResidents;
        private LocalDateTime createdAt;
    }

    @Data
    public static class ResidentRequest {
        @NotBlank(message = "Họ tên cư dân không được để trống")
        @Size(max = 120)
        private String fullName;

        @NotBlank(message = "CCCD/CMND không được để trống")
        @Size(max = 30)
        private String idCardNumber;

        private LocalDate dateOfBirth;
        private String gender;

        @NotBlank(message = "Số điện thoại không được để trống")
        @Size(max = 20)
        private String phone;

        @Email(message = "Email không hợp lệ")
        private String email;

        @Size(max = 200)
        private String hometown;

        private Long userId;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResidentResponse {
        private Long id;
        private Long userId;
        private String username;
        private String fullName;
        private String idCardNumber;
        private LocalDate dateOfBirth;
        private String gender;
        private String phone;
        private String email;
        private String hometown;
        private String status;
        private List<ResidencyItemDto> residencies;
        private LocalDateTime createdAt;
    }

    @Data
    public static class AssignResidentRequest {
        @NotNull(message = "Căn hộ không được để trống")
        private Long apartmentId;

        @NotNull(message = "Cư dân không được để trống")
        private Long residentId;

        @NotNull(message = "Vai trò cư trú không được để trống")
        private RelationshipType relationshipType;

        @NotNull(message = "Ngày bắt đầu không được để trống")
        private LocalDate startDate;

        private boolean primaryResident;
        private String note;
    }

    @Data
    public static class EndResidencyRequest {
        @NotNull(message = "Ngày kết thúc không được để trống")
        private LocalDate endDate;
        private String note;
    }

    @Data
    public static class MoveApartmentRequest {
        @NotNull(message = "Căn hộ mới không được để trống")
        private Long newApartmentId;
        @NotNull(message = "Vai trò cư trú không được để trống")
        private RelationshipType relationshipType;
        @NotNull(message = "Ngày chuyển không được để trống")
        private LocalDate moveDate;
        private boolean primaryResident;
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResidencyItemDto {
        private Long id;
        private Long apartmentId;
        private String apartmentCode;
        private String floorName;
        private Long residentId;
        private String residentName;
        private String residentPhone;
        private RelationshipType relationshipType;
        private LocalDate startDate;
        private LocalDate endDate;
        private boolean primaryResident;
        private boolean active;
        private String note;
    }

    @Data
    public static class VehicleRequest {
        @NotNull(message = "Căn hộ không được để trống")
        private Long apartmentId;

        private Long residentId;

        @NotNull(message = "Loại phương tiện không được để trống")
        private VehicleType vehicleType;

        @NotBlank(message = "Biển số xe không được để trống")
        @Size(max = 30)
        private String licensePlate;

        @Size(max = 60)
        private String brand;

        @Size(max = 60)
        private String model;

        @Size(max = 30)
        private String color;

        private LocalDate registeredAt;
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleResponse {
        private Long id;
        private Long apartmentId;
        private String apartmentCode;
        private Long residentId;
        private String residentName;
        private VehicleType vehicleType;
        private String licensePlate;
        private String brand;
        private String model;
        private String color;
        private VehicleStatus status;
        private LocalDate registeredAt;
        private LocalDate deactivatedAt;
        private String note;
    }
}
