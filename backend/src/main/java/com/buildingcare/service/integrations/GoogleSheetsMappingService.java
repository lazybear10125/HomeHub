package com.buildingcare.service.integrations;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class GoogleSheetsMappingService {

    public record ModuleSpec(
            String moduleName,
            String sheetName,
            String displayName,
            List<String> headers,
            Set<String> editableImportFields,
            boolean readOnlyFromSheet
    ) {}

    public static final Set<String> RESTRICTED_SENSITIVE_FIELDS = Set.of(
            "password", "passwordHash", "jwt", "refreshToken", "session", "apiKey", "secret",
            "idCardNumber", "signerIdCard", "documentStoredPath", "storedPath", "proofImageUrl",
            "meterImageUrl", "roles", "role", "verifiedBy", "terminatedBy", "confirmedBy"
    );

    private static final List<ModuleSpec> MODULE_SPECS = List.of(
            new ModuleSpec("BUILDINGS", "Buildings", "Tòa nhà",
                    List.of("stableKey", "code", "name", "address", "description", "status", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("name", "address", "description"), false),
            new ModuleSpec("FLOORS", "Floors", "Tầng",
                    List.of("stableKey", "buildingCode", "floorNumber", "name", "description", "status", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("name", "description"), false),
            new ModuleSpec("APARTMENTS", "Apartments", "Căn hộ",
                    List.of("stableKey", "apartmentCode", "buildingCode", "floorNumber", "apartmentNumber", "area", "roomCount", "status", "note", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("note"), false),
            new ModuleSpec("RESIDENTS", "Residents", "Cư dân (được phép)",
                    List.of("stableKey", "fullName", "phone", "email", "hometown", "status", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("fullName", "hometown"), false),
            new ModuleSpec("APARTMENT_RELATIONSHIPS", "Apartment Relationships", "Quan hệ sở hữu & cư trú",
                    List.of("stableKey", "apartmentCode", "residentName", "relationshipKind", "startDate", "endDate", "active", "status", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of(), true),
            new ModuleSpec("CONTRACTS", "Contracts", "Hợp đồng (Metadata)",
                    List.of("stableKey", "contractCode", "apartmentCode", "contractType", "signerName", "signerRole", "signedDate", "startDate", "endDate", "status", "note", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("note"), false),
            new ModuleSpec("VEHICLES", "Vehicles", "Phương tiện",
                    List.of("stableKey", "apartmentCode", "residentName", "vehicleType", "licensePlate", "brand", "color", "status", "note", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("note"), false),
            new ModuleSpec("FEE_TYPES", "Fee Types", "Danh mục phí",
                    List.of("stableKey", "code", "name", "unit", "calculationMethod", "defaultUnitPrice", "category", "active", "description", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("description"), false),
            new ModuleSpec("INVOICES", "Invoices", "Hóa đơn",
                    List.of("stableKey", "invoiceCode", "apartmentCode", "billingMonth", "billingYear", "dueDate", "totalAmount", "paidAmount", "remainingAmount", "status", "note", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("note"), false),
            new ModuleSpec("INVOICE_ITEMS", "Invoice Items", "Chi tiết khoản thu",
                    List.of("stableKey", "invoiceCode", "apartmentCode", "feeName", "unit", "quantity", "unitPrice", "amount", "note", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of(), true),
            new ModuleSpec("PAYMENTS", "Payments", "Thanh toán (tối thiểu)",
                    List.of("stableKey", "paymentCode", "invoiceCode", "apartmentCode", "amount", "paymentMethod", "status", "paidAt", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of(), true),
            new ModuleSpec("COMPLAINTS", "Complaints", "Phản ánh cư dân",
                    List.of("stableKey", "code", "apartmentCode", "categoryName", "title", "priority", "status", "dueDate", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of(), true),
            new ModuleSpec("TECHNICIAN_TASKS", "Technician Tasks", "Công việc kỹ thuật",
                    List.of("stableKey", "complaintCode", "apartmentCode", "technicianName", "status", "current", "assignedAt", "acceptedAt", "dueDate", "note", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("note"), false),
            new ModuleSpec("ANNOUNCEMENTS", "Announcements", "Thông báo chung",
                    List.of("stableKey", "title", "announcementType", "targetType", "targetRole", "publishedAt", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("title"), false),
            new ModuleSpec("MAINTENANCE", "Maintenance", "Lịch bảo trì thiết bị",
                    List.of("stableKey", "assetCode", "assetName", "title", "frequencyDays", "nextDueDate", "technicianName", "active", "description", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("description"), false),
            new ModuleSpec("BUILDING_ASSETS", "Building Assets", "Thiết bị tòa nhà",
                    List.of("stableKey", "code", "name", "category", "buildingCode", "location", "serialNumber", "status", "installedDate", "note", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("location", "note"), false),
            new ModuleSpec("UTILITY_TARIFFS", "Utility Tariffs", "Biểu giá điện nước",
                    List.of("stableKey", "code", "name", "utilityType", "pricingMethod", "fixedUnitPrice", "vatPercent", "surchargePercent", "surchargeFixed", "effectiveFrom", "effectiveTo", "active", "description", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("description"), false),
            new ModuleSpec("UTILITY_METER_READINGS", "Utility Readings", "Chỉ số điện nước",
                    List.of("stableKey", "apartmentCode", "utilityType", "billingMonth", "billingYear", "previousIndex", "currentIndex", "consumption", "status", "anomalyFlag", "note", "createdAt", "updatedAt", "syncSource", "version"),
                    Set.of("note"), false),
            new ModuleSpec("REPORTS", "Reports", "Báo cáo tổng hợp",
                    List.of("stableKey", "metric", "category", "amountOrCount", "updatedAt", "syncSource", "version"),
                    Set.of(), true),
            new ModuleSpec("SYNC_LOGS", "Sync Logs", "Lịch sử đồng bộ",
                    List.of("stableKey", "moduleName", "sheetName", "direction", "syncMode", "successCount", "failedCount", "status", "startedAt", "finishedAt"),
                    Set.of(), true)
    );

    private static final Set<String> MANAGER_MODULES = Set.of(
            "BUILDINGS", "FLOORS", "APARTMENTS", "RESIDENTS", "APARTMENT_RELATIONSHIPS",
            "CONTRACTS", "VEHICLES", "COMPLAINTS", "ANNOUNCEMENTS", "MAINTENANCE",
            "BUILDING_ASSETS", "UTILITY_METER_READINGS", "REPORTS"
    );
    private static final Set<String> ACCOUNTANT_MODULES = Set.of(
            "FEE_TYPES", "UTILITY_TARIFFS", "UTILITY_METER_READINGS", "INVOICES", "INVOICE_ITEMS", "PAYMENTS", "REPORTS"
    );
    private static final Set<String> TECHNICIAN_MODULES = Set.of(
            "COMPLAINTS", "TECHNICIAN_TASKS", "MAINTENANCE", "BUILDING_ASSETS", "UTILITY_METER_READINGS"
    );

    private final BuildingRepository buildingRepository;
    private final FloorRepository floorRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentContractRepository contractRepository;
    private final VehicleRepository vehicleRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ComplaintRepository complaintRepository;
    private final ComplaintAssignmentRepository assignmentRepository;
    private final AnnouncementRepository announcementRepository;
    private final MaintenanceScheduleRepository maintenanceScheduleRepository;
    private final BuildingAssetRepository buildingAssetRepository;
    private final UtilityTariffRepository utilityTariffRepository;
    private final UtilityMeterReadingRepository utilityMeterReadingRepository;
    private final GoogleSheetsSyncLogRepository syncLogRepository;
    private final ObjectMapper objectMapper;

    public List<ModuleSpec> getAllSpecs() {
        return MODULE_SPECS;
    }

    public ModuleSpec getSpecOrThrow(String moduleName) {
        if (moduleName == null) {
            throw new BusinessException("Tên module không hợp lệ");
        }
        String norm = moduleName.trim().toUpperCase(Locale.ROOT);
        return MODULE_SPECS.stream()
                .filter(s -> s.moduleName().equals(norm) || s.sheetName().equalsIgnoreCase(moduleName.trim()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Không hỗ trợ module Google Sheets: " + moduleName));
    }

    public boolean isModuleAccessibleForCurrentUser(String moduleName) {
        if (SecurityUtils.hasRole(RoleCode.ADMIN)) {
            return true;
        }
        if (SecurityUtils.hasRole(RoleCode.MANAGER) && MANAGER_MODULES.contains(moduleName)) {
            return true;
        }
        if (SecurityUtils.hasRole(RoleCode.ACCOUNTANT) && ACCOUNTANT_MODULES.contains(moduleName)) {
            return true;
        }
        return SecurityUtils.hasRole(RoleCode.TECHNICIAN) && TECHNICIAN_MODULES.contains(moduleName);
    }

    public void requireModuleAccess(String moduleName) {
        if (!isModuleAccessibleForCurrentUser(moduleName)) {
            throw new ForbiddenException("Bạn không có quyền truy cập đồng bộ module " + moduleName);
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> buildExportRows(String moduleName) {
        String mod = getSpecOrThrow(moduleName).moduleName();
        return switch (mod) {
            case "BUILDINGS" -> buildingRepository.findAll().stream().map(b -> orderedRow(
                    "stableKey", "BUILDING:" + b.getId(),
                    "code", b.getCode(),
                    "name", b.getName(),
                    "address", safe(b.getAddress()),
                    "description", safe(b.getDescription()),
                    "status", safe(b.getStatus()),
                    "createdAt", str(b.getCreatedAt()),
                    "updatedAt", str(b.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(b.getUpdatedAt(), null)
            )).toList();
            case "FLOORS" -> floorRepository.findAll().stream().map(f -> orderedRow(
                    "stableKey", "FLOOR:" + f.getId(),
                    "buildingCode", f.getBuilding() != null ? f.getBuilding().getCode() : "",
                    "floorNumber", f.getFloorNumber(),
                    "name", f.getName(),
                    "description", safe(f.getDescription()),
                    "status", safe(f.getStatus()),
                    "createdAt", str(f.getCreatedAt()),
                    "updatedAt", str(f.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(f.getUpdatedAt(), null)
            )).toList();
            case "APARTMENTS" -> apartmentRepository.findAll().stream()
                    .filter(a -> a.getDeletedAt() == null)
                    .map(a -> orderedRow(
                            "stableKey", "APARTMENT:" + a.getId(),
                            "apartmentCode", a.getApartmentCode(),
                            "buildingCode", a.getBuilding() != null ? a.getBuilding().getCode() : "",
                            "floorNumber", a.getFloorNumber(),
                            "apartmentNumber", a.getApartmentNumber(),
                            "area", a.getArea(),
                            "roomCount", a.getRoomCount(),
                            "status", a.getStatus().name(),
                            "note", safe(a.getNote()),
                            "createdAt", str(a.getCreatedAt()),
                            "updatedAt", str(a.getUpdatedAt()),
                            "syncSource", "HOMEHUB",
                            "version", versionOf(a.getUpdatedAt(), null)
                    )).toList();
            case "RESIDENTS" -> residentRepository.findAll().stream()
                    .filter(r -> r.getDeletedAt() == null)
                    .map(r -> orderedRow(
                            "stableKey", "RESIDENT:" + r.getId(),
                            "fullName", r.getFullName(),
                            "phone", maskPhone(r.getPhone()),
                            "email", safe(r.getEmail()),
                            "hometown", safe(r.getHometown()),
                            "status", safe(r.getStatus()),
                            "createdAt", str(r.getCreatedAt()),
                            "updatedAt", str(r.getUpdatedAt()),
                            "syncSource", "HOMEHUB",
                            "version", versionOf(r.getUpdatedAt(), null)
                    )).toList();
            case "APARTMENT_RELATIONSHIPS" -> {
                List<Map<String, Object>> rels = new ArrayList<>();
                apartmentOwnerRepository.findAll().forEach(ao -> rels.add(orderedRow(
                        "stableKey", "OWNER_REL:" + ao.getId(),
                        "apartmentCode", ao.getApartment().getApartmentCode(),
                        "residentName", ao.getResident().getFullName(),
                        "relationshipKind", "OWNER (" + ao.getOwnershipType() + ")",
                        "startDate", str(ao.getStartDate()),
                        "endDate", str(ao.getEndDate()),
                        "active", ao.isActive(),
                        "status", ao.getVerificationStatus(),
                        "createdAt", str(ao.getCreatedAt()),
                        "updatedAt", str(ao.getUpdatedAt()),
                        "syncSource", "HOMEHUB",
                        "version", versionOf(ao.getUpdatedAt(), null)
                )));
                apartmentResidentRepository.findAll().forEach(ar -> rels.add(orderedRow(
                        "stableKey", "RES_REL:" + ar.getId(),
                        "apartmentCode", ar.getApartment().getApartmentCode(),
                        "residentName", ar.getResident().getFullName(),
                        "relationshipKind", ar.getRelationshipType().name(),
                        "startDate", str(ar.getStartDate()),
                        "endDate", str(ar.getEndDate()),
                        "active", ar.isActive(),
                        "status", ar.getStatus().name(),
                        "createdAt", str(ar.getCreatedAt()),
                        "updatedAt", str(ar.getUpdatedAt()),
                        "syncSource", "HOMEHUB",
                        "version", versionOf(ar.getUpdatedAt(), null)
                )));
                yield rels;
            }
            case "CONTRACTS" -> contractRepository.findByDeletedAtIsNullOrderByUpdatedAtDesc().stream().map(c -> orderedRow(
                    "stableKey", "CONTRACT:" + c.getId(),
                    "contractCode", c.getContractCode(),
                    "apartmentCode", c.getApartment().getApartmentCode(),
                    "contractType", c.getContractType().name(),
                    "signerName", c.getSignerName(),
                    "signerRole", c.getSignerRole().name(),
                    "signedDate", str(c.getSignedDate()),
                    "startDate", str(c.getStartDate()),
                    "endDate", str(c.getEndDate()),
                    "status", c.getStatus().name(),
                    "note", safe(c.getNote()),
                    "createdAt", str(c.getCreatedAt()),
                    "updatedAt", str(c.getUpdatedAt()),
                    "syncSource", safe(c.getSyncSource()),
                    "version", versionOf(c.getUpdatedAt(), c.getVersion())
            )).toList();
            case "VEHICLES" -> vehicleRepository.findAll().stream().map(v -> orderedRow(
                    "stableKey", "VEHICLE:" + v.getId(),
                    "apartmentCode", v.getApartment().getApartmentCode(),
                    "residentName", v.getResident() != null ? v.getResident().getFullName() : "",
                    "vehicleType", v.getVehicleType().name(),
                    "licensePlate", v.getLicensePlate(),
                    "brand", safe(v.getBrand()),
                    "color", safe(v.getColor()),
                    "status", v.getStatus().name(),
                    "note", safe(v.getNote()),
                    "createdAt", str(v.getCreatedAt()),
                    "updatedAt", str(v.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(v.getUpdatedAt(), null)
            )).toList();
            case "FEE_TYPES" -> feeTypeRepository.findAllByOrderByActiveDescNameAsc().stream().map(f -> orderedRow(
                    "stableKey", "FEE_TYPE:" + f.getId(),
                    "code", f.getCode(),
                    "name", f.getName(),
                    "unit", f.getUnit(),
                    "calculationMethod", f.getCalculationMethod().name(),
                    "defaultUnitPrice", f.getDefaultUnitPrice(),
                    "category", f.getCategory().name(),
                    "active", f.isActive(),
                    "description", safe(f.getDescription()),
                    "createdAt", str(f.getCreatedAt()),
                    "updatedAt", str(f.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(f.getUpdatedAt(), null)
            )).toList();
            case "INVOICES" -> invoiceRepository.findWithItemsByPeriod(null, null).stream().map(i -> orderedRow(
                    "stableKey", "INVOICE:" + i.getId(),
                    "invoiceCode", i.getInvoiceCode(),
                    "apartmentCode", i.getApartment().getApartmentCode(),
                    "billingMonth", i.getBillingMonth(),
                    "billingYear", i.getBillingYear(),
                    "dueDate", str(i.getDueDate()),
                    "totalAmount", i.getTotalAmount(),
                    "paidAmount", i.getPaidAmount(),
                    "remainingAmount", i.getRemainingAmount(),
                    "status", i.getStatus().name(),
                    "note", safe(i.getNote()),
                    "createdAt", str(i.getCreatedAt()),
                    "updatedAt", str(i.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(i.getUpdatedAt(), null)
            )).toList();
            case "INVOICE_ITEMS" -> invoiceRepository.findWithItemsByPeriod(null, null).stream()
                    .flatMap(inv -> inv.getItems().stream().map(it -> orderedRow(
                            "stableKey", "INVOICE_ITEM:" + it.getId(),
                            "invoiceCode", inv.getInvoiceCode(),
                            "apartmentCode", inv.getApartment().getApartmentCode(),
                            "feeName", it.getFeeNameSnapshot(),
                            "unit", it.getUnitSnapshot(),
                            "quantity", it.getQuantity(),
                            "unitPrice", it.getUnitPriceSnapshot(),
                            "amount", it.getAmount(),
                            "note", safe(it.getNote()),
                            "createdAt", str(inv.getCreatedAt()),
                            "updatedAt", str(inv.getUpdatedAt()),
                            "syncSource", "HOMEHUB",
                            "version", versionOf(inv.getUpdatedAt(), null)
                    ))).toList();
            case "PAYMENTS" -> paymentRepository.findAll().stream().map(p -> orderedRow(
                    "stableKey", "PAYMENT:" + p.getId(),
                    "paymentCode", p.getPaymentCode(),
                    "invoiceCode", p.getInvoice().getInvoiceCode(),
                    "apartmentCode", p.getApartment().getApartmentCode(),
                    "amount", p.getAmount(),
                    "paymentMethod", p.getPaymentMethod().name(),
                    "status", p.getStatus().name(),
                    "paidAt", str(p.getPaidAt()),
                    "createdAt", str(p.getCreatedAt()),
                    "updatedAt", str(p.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(p.getUpdatedAt(), null)
            )).toList();
            case "COMPLAINTS" -> complaintRepository.findAll().stream().map(c -> orderedRow(
                    "stableKey", "COMPLAINT:" + c.getId(),
                    "code", c.getCode(),
                    "apartmentCode", c.getApartment().getApartmentCode(),
                    "categoryName", c.getCategory().getName(),
                    "title", c.getTitle(),
                    "priority", c.getPriority().name(),
                    "status", c.getStatus().name(),
                    "dueDate", str(c.getDueDate()),
                    "createdAt", str(c.getCreatedAt()),
                    "updatedAt", str(c.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(c.getUpdatedAt(), null)
            )).toList();
            case "TECHNICIAN_TASKS" -> assignmentRepository.findAll().stream().map(t -> orderedRow(
                    "stableKey", "TASK:" + t.getId(),
                    "complaintCode", t.getComplaint().getCode(),
                    "apartmentCode", t.getComplaint().getApartment().getApartmentCode(),
                    "technicianName", t.getTechnician().getFullName(),
                    "status", t.getStatus().name(),
                    "current", t.isCurrent(),
                    "assignedAt", str(t.getAssignedAt()),
                    "acceptedAt", str(t.getAcceptedAt()),
                    "dueDate", str(t.getDueDate()),
                    "note", safe(t.getNote()),
                    "createdAt", str(t.getAssignedAt()),
                    "updatedAt", str(t.getAcceptedAt() != null ? t.getAcceptedAt() : t.getAssignedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(t.getAcceptedAt() != null ? t.getAcceptedAt() : t.getAssignedAt(), null)
            )).toList();
            case "ANNOUNCEMENTS" -> announcementRepository.findAll().stream().map(a -> orderedRow(
                    "stableKey", "ANNOUNCEMENT:" + a.getId(),
                    "title", a.getTitle(),
                    "announcementType", a.getAnnouncementType().name(),
                    "targetType", a.getTargetType().name(),
                    "targetRole", safe(a.getTargetRole()),
                    "publishedAt", str(a.getPublishedAt()),
                    "createdAt", str(a.getCreatedAt()),
                    "updatedAt", str(a.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(a.getUpdatedAt(), null)
            )).toList();
            case "MAINTENANCE" -> maintenanceScheduleRepository.findAllWithDetailsOrderByNextDueDate().stream().map(m -> orderedRow(
                    "stableKey", "MAINTENANCE:" + m.getId(),
                    "assetCode", m.getAsset().getCode(),
                    "assetName", m.getAsset().getName(),
                    "title", m.getTitle(),
                    "frequencyDays", m.getFrequencyDays(),
                    "nextDueDate", str(m.getNextDueDate()),
                    "technicianName", m.getAssignedTechnician() != null ? m.getAssignedTechnician().getFullName() : "",
                    "active", m.isActive(),
                    "description", safe(m.getDescription()),
                    "createdAt", str(m.getCreatedAt()),
                    "updatedAt", str(m.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(m.getUpdatedAt(), null)
            )).toList();
            case "BUILDING_ASSETS" -> buildingAssetRepository.findAllWithBuildingOrderByCode().stream().map(a -> orderedRow(
                    "stableKey", "ASSET:" + a.getId(),
                    "code", a.getCode(),
                    "name", a.getName(),
                    "category", a.getCategory(),
                    "buildingCode", a.getBuilding() != null ? a.getBuilding().getCode() : "",
                    "location", safe(a.getLocation()),
                    "serialNumber", safe(a.getSerialNumber()),
                    "status", safe(a.getStatus()),
                    "installedDate", str(a.getInstalledDate()),
                    "note", safe(a.getNote()),
                    "createdAt", str(a.getCreatedAt()),
                    "updatedAt", str(a.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(a.getUpdatedAt(), null)
            )).toList();
            case "UTILITY_TARIFFS" -> utilityTariffRepository.findAllWithTiersOrderByEffective().stream().map(t -> orderedRow(
                    "stableKey", "TARIFF:" + t.getId(),
                    "code", t.getCode(),
                    "name", t.getName(),
                    "utilityType", t.getUtilityType().name(),
                    "pricingMethod", t.getPricingMethod().name(),
                    "fixedUnitPrice", t.getFixedUnitPrice() != null ? t.getFixedUnitPrice() : "",
                    "vatPercent", t.getVatPercent(),
                    "surchargePercent", t.getSurchargePercent(),
                    "surchargeFixed", t.getSurchargeFixed(),
                    "effectiveFrom", str(t.getEffectiveFrom()),
                    "effectiveTo", str(t.getEffectiveTo()),
                    "active", t.isActive(),
                    "description", safe(t.getDescription()),
                    "createdAt", str(t.getCreatedAt()),
                    "updatedAt", str(t.getUpdatedAt()),
                    "syncSource", "HOMEHUB",
                    "version", versionOf(t.getUpdatedAt(), null)
            )).toList();
            case "UTILITY_METER_READINGS" -> utilityMeterReadingRepository.findAllWithApartmentOrderByPeriod().stream().map(r -> {
                LocalDateTime ts = r.getConfirmedAt() != null ? r.getConfirmedAt() : r.getRecordedAt();
                return orderedRow(
                        "stableKey", "UTILITY_READING:" + r.getId(),
                        "apartmentCode", r.getApartment().getApartmentCode(),
                        "utilityType", r.getUtilityType().name(),
                        "billingMonth", r.getBillingMonth(),
                        "billingYear", r.getBillingYear(),
                        "previousIndex", r.getPreviousIndex(),
                        "currentIndex", r.getCurrentIndex() != null ? r.getCurrentIndex() : "",
                        "consumption", r.getConsumption(),
                        "status", r.getStatus().name(),
                        "anomalyFlag", r.isAnomalyFlag(),
                        "note", safe(r.getNote()),
                        "createdAt", str(r.getRecordedAt()),
                        "updatedAt", str(ts),
                        "syncSource", "HOMEHUB",
                        "version", versionOf(ts, null)
                );
            }).toList();
            case "REPORTS" -> {
                BigDecimal totalBilled = invoiceRepository.sumTotalAmount();
                BigDecimal totalPaid = invoiceRepository.sumPaidAmount();
                BigDecimal totalDebt = invoiceRepository.sumRemainingAmount();
                String ts = str(LocalDateTime.now());
                yield List.<Map<String, Object>>of(
                        orderedRow("stableKey", "REPORT:APARTMENTS_TOTAL", "metric", "Tong so can ho", "category", "BUILDING",
                                "amountOrCount", apartmentRepository.countByDeletedAtIsNull(), "updatedAt", ts, "syncSource", "SYSTEM", "version", 1L),
                        orderedRow("stableKey", "REPORT:INVOICE_BILLED", "metric", "Tong tien da phat hanh", "category", "FINANCE",
                                "amountOrCount", totalBilled != null ? totalBilled : BigDecimal.ZERO, "updatedAt", ts, "syncSource", "SYSTEM", "version", 1L),
                        orderedRow("stableKey", "REPORT:INVOICE_COLLECTED", "metric", "Tong da thu", "category", "FINANCE",
                                "amountOrCount", totalPaid != null ? totalPaid : BigDecimal.ZERO, "updatedAt", ts, "syncSource", "SYSTEM", "version", 1L),
                        orderedRow("stableKey", "REPORT:INVOICE_DEBT", "metric", "Tong cong no con lai", "category", "FINANCE",
                                "amountOrCount", totalDebt != null ? totalDebt : BigDecimal.ZERO, "updatedAt", ts, "syncSource", "SYSTEM", "version", 1L)
                );
            }
            case "SYNC_LOGS" -> syncLogRepository.findAllByOrderByStartedAtDescIdDesc(PageRequest.of(0, 200)).getContent().stream().map(l -> orderedRow(
                    "stableKey", "SYNCLOG:" + l.getId(),
                    "moduleName", l.getModuleName(),
                    "sheetName", safe(l.getSheetName()),
                    "direction", l.getDirection(),
                    "syncMode", l.getSyncMode(),
                    "successCount", l.getSuccessCount(),
                    "failedCount", l.getFailedCount(),
                    "status", l.getStatus(),
                    "startedAt", str(l.getStartedAt()),
                    "finishedAt", str(l.getFinishedAt())
            )).toList();
            default -> List.of();
        };
    }

    public String computeRowHash(List<String> headers, Map<String, Object> row) {
        StringBuilder sb = new StringBuilder();
        for (String h : headers) {
            if ("syncSource".equals(h) || "updatedAt".equals(h)) {
                continue;
            }
            sb.append(h).append('=').append(normalizeCell(row.get(h))).append('|');
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot compute SHA-256 hash", ex);
        }
    }

    public String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }

    public long extractEntityId(String stableKey) {
        if (stableKey == null || !stableKey.contains(":")) {
            return -1L;
        }
        try {
            return Long.parseLong(stableKey.substring(stableKey.lastIndexOf(':') + 1).trim());
        } catch (NumberFormatException ex) {
            return -1L;
        }
    }

    public static String normalizeCell(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private Long versionOf(LocalDateTime updatedAt, Long explicitVersion) {
        if (explicitVersion != null && explicitVersion > 0) {
            return explicitVersion;
        }
        return updatedAt != null ? updatedAt.toEpochSecond(ZoneOffset.UTC) : 1L;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return "";
        String p = phone.trim();
        if (p.length() <= 4) return "****";
        return p.substring(0, 3) + "****" + p.substring(p.length() - 3);
    }

    private Map<String, Object> orderedRow(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    private String safe(String v) {
        return v != null ? v : "";
    }

    private String str(Object v) {
        return v != null ? v.toString() : "";
    }
}
