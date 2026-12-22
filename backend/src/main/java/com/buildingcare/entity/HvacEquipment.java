package com.buildingcare.entity;

import com.buildingcare.entity.enums.HvacEquipmentType;
import com.buildingcare.entity.enums.HvacOperatingStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hvac_equipment",
        indexes = {
                @Index(name = "idx_hvac_eq_type_status", columnList = "equipment_type, operating_status"),
                @Index(name = "idx_hvac_eq_floor_zone", columnList = "floor_number, zone_name")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HvacEquipment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "equipment_code", nullable = false, unique = true, length = 40)
    private String equipmentCode;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_type", nullable = false, length = 40)
    private HvacEquipmentType equipmentType;

    @Column(length = 100)
    private String manufacturer;

    @Column(length = 100)
    private String model;

    @Column(name = "serial_number", length = 100)
    private String serialNumber;

    @Column(name = "building_name", length = 120)
    @Builder.Default
    private String buildingName = "Trung tâm thương mại";

    @Column(length = 150)
    private String location;

    @Column(name = "floor_number")
    @Builder.Default
    private Integer floor = 3;

    @Column(name = "zone_name", length = 120)
    private String zone;

    @Column(name = "rated_capacity", length = 80)
    private String ratedCapacity;

    @Column(name = "installation_date")
    private LocalDate installationDate;

    @Column(name = "warranty_expiry_date")
    private LocalDate warrantyExpiryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "operating_status", nullable = false, length = 30)
    @Builder.Default
    private HvacOperatingStatus operatingStatus = HvacOperatingStatus.RUNNING;

    @Column(name = "maintenance_status", nullable = false, length = 40)
    @Builder.Default
    private String maintenanceStatus = "UP_TO_DATE";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_technician_id")
    private User assignedTechnician;

    @Column(length = 600)
    private String description;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.operatingStatus == null) {
            this.operatingStatus = HvacOperatingStatus.RUNNING;
        }
        if (this.maintenanceStatus == null || this.maintenanceStatus.isBlank()) {
            this.maintenanceStatus = "UP_TO_DATE";
        }
        if (this.buildingName == null || this.buildingName.isBlank()) {
            this.buildingName = "Trung tâm thương mại";
        }
        if (this.floor == null) {
            this.floor = 3;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
