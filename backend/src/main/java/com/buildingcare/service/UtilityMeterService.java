package com.buildingcare.service;

import com.buildingcare.dto.finance.UtilityDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ai.UtilityMeterAiService;
import com.buildingcare.service.integrations.SyncChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UtilityMeterService {

    private final UtilityMeterReadingRepository readingRepository;
    private final UtilityBillingPeriodRepository periodRepository;
    private final ApartmentRepository apartmentRepository;
    private final UserRepository userRepository;
    private final BuildingService buildingService;
    private final UtilityTariffService tariffService;
    private final UtilityMeterAiService meterAiService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final ExcelExportService excelExportService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<UtilityDtos.MeterReadingRowDto> getPeriodReadings(int year, int month, UtilityType utilityType) {
        return getPeriodReadings(year, month, utilityType, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<UtilityDtos.MeterReadingRowDto> getPeriodReadings(
            int year,
            int month,
            UtilityType utilityType,
            Integer floorNumber,
            UtilityReadingStatus statusFilter,
            String keyword) {

        List<Apartment> apartments = apartmentRepository.findAll().stream()
                .filter(a -> a.getDeletedAt() == null)
                .sorted(Comparator.comparing(Apartment::getApartmentCode))
                .toList();

        UtilityBillingPeriod period = periodRepository
                .findByUtilityTypeAndBillingYearAndBillingMonth(utilityType, year, month)
                .orElse(null);

        Map<Long, UtilityMeterReading> existingByApartment = readingRepository
                .findByPeriodWithApartment(year, month, utilityType)
                .stream()
                .collect(Collectors.toMap(r -> r.getApartment().getId(), Function.identity(), (a, b) -> a));

        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim().toLowerCase(Locale.ROOT);
        List<UtilityDtos.MeterReadingRowDto> rows = new ArrayList<>();

        for (Apartment apt : apartments) {
            if (floorNumber != null && !Objects.equals(apt.getFloorNumber(), floorNumber)) {
                continue;
            }
            if (kw != null && !apt.getApartmentCode().toLowerCase(Locale.ROOT).contains(kw)
                    && (apt.getBuilding() == null || !apt.getBuilding().getName().toLowerCase(Locale.ROOT).contains(kw))) {
                continue;
            }

            UtilityMeterReading existing = existingByApartment.get(apt.getId());
            UtilityDtos.MeterReadingRowDto dto;
            if (existing != null) {
                dto = toDto(existing);
            } else {
                BigDecimal suggestedPrev = resolveSuggestedPreviousIndex(apt.getId(), utilityType, year, month);
                dto = UtilityDtos.MeterReadingRowDto.builder()
                        .periodId(period != null ? period.getId() : null)
                        .apartmentId(apt.getId())
                        .apartmentCode(apt.getApartmentCode())
                        .buildingName(apt.getBuilding() != null ? apt.getBuilding().getName() : null)
                        .floorNumber(apt.getFloorNumber())
                        .utilityType(utilityType)
                        .billingMonth(month)
                        .billingYear(year)
                        .previousIndex(suggestedPrev)
                        .currentIndex(null)
                        .consumption(BigDecimal.ZERO)
                        .status(UtilityReadingStatus.NOT_RECORDED)
                        .assignedTechnicianId(period != null && period.getAssignedUser() != null ? period.getAssignedUser().getId() : null)
                        .assignedTechnicianName(period != null && period.getAssignedUser() != null ? period.getAssignedUser().getFullName() : null)
                        .recorded(false)
                        .build();
            }

            if (statusFilter != null && dto.getStatus() != statusFilter) {
                continue;
            }
            rows.add(dto);
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public UtilityDtos.UtilityOverviewDto getPeriodOverview(int year, int month, UtilityType utilityType) {
        List<UtilityDtos.MeterReadingRowDto> allRows = getPeriodReadings(year, month, utilityType);
        UtilityBillingPeriod period = periodRepository
                .findByUtilityTypeAndBillingYearAndBillingMonth(utilityType, year, month)
                .orElse(null);

        long notRecorded = 0;
        long recorded = 0;
        long pendingConfirm = 0;
        long confirmed = 0;
        long anomaly = 0;
        long billed = 0;
        BigDecimal totalConsumption = BigDecimal.ZERO;
        BigDecimal totalEstimatedAmount = BigDecimal.ZERO;

        for (UtilityDtos.MeterReadingRowDto row : allRows) {
            UtilityReadingStatus st = row.getStatus() != null ? row.getStatus() : UtilityReadingStatus.NOT_RECORDED;
            switch (st) {
                case NOT_RECORDED -> notRecorded++;
                case RECORDED -> recorded++;
                case PENDING_CONFIRMATION -> {
                    recorded++;
                    pendingConfirm++;
                }
                case CONFIRMED -> {
                    recorded++;
                    confirmed++;
                }
                case ANOMALY -> {
                    if (row.getCurrentIndex() != null) recorded++;
                    anomaly++;
                }
                case BILLED -> {
                    recorded++;
                    confirmed++;
                    billed++;
                }
            }
            if (row.getConsumption() != null && row.getConsumption().compareTo(BigDecimal.ZERO) > 0) {
                totalConsumption = totalConsumption.add(row.getConsumption());
            }
            if (row.getCalculatedTotalAmount() != null) {
                totalEstimatedAmount = totalEstimatedAmount.add(row.getCalculatedTotalAmount());
            }
        }

        UtilityDtos.TariffResponse activeTariff = tariffService
                .resolveEffectiveTariff(utilityType, year, month)
                .map(tariffService::toDto)
                .orElse(null);

        return UtilityDtos.UtilityOverviewDto.builder()
                .utilityType(utilityType)
                .billingYear(year)
                .billingMonth(month)
                .period(period != null ? toPeriodDto(period, allRows) : null)
                .totalApartments(allRows.size())
                .notRecordedCount(notRecorded)
                .recordedCount(recorded)
                .pendingConfirmationCount(pendingConfirm)
                .confirmedCount(confirmed)
                .anomalyCount(anomaly)
                .billedCount(billed)
                .totalConsumption(totalConsumption)
                .totalEstimatedAmount(totalEstimatedAmount)
                .activeTariff(activeTariff)
                .build();
    }

    @Transactional
    public List<UtilityDtos.MeterReadingRowDto> batchSaveReadings(UtilityDtos.BatchMeterReadingRequest req) {
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        UtilityBillingPeriod period = periodRepository
                .findByUtilityTypeAndBillingYearAndBillingMonth(req.getUtilityType(), req.getBillingYear(), req.getBillingMonth())
                .orElse(null);
        ensurePeriodEditable(period);

        UtilityTariff effectiveTariff = tariffService
                .resolveEffectiveTariff(req.getUtilityType(), req.getBillingYear(), req.getBillingMonth())
                .orElse(null);

        List<UtilityDtos.MeterReadingRowDto> saved = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (UtilityDtos.MeterReadingInput item : req.getReadings()) {
            Apartment apt = apartmentRepository.findByIdAndDeletedAtIsNull(item.getApartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ ID " + item.getApartmentId()));

            if (item.getCurrentIndex().compareTo(item.getPreviousIndex()) < 0) {
                throw new BusinessException("Chỉ số mới của căn hộ " + apt.getApartmentCode()
                        + " không được nhỏ hơn chỉ số cũ");
            }

            UtilityMeterReading entity = readingRepository
                    .findByApartmentIdAndUtilityTypeAndBillingYearAndBillingMonth(
                            apt.getId(), req.getUtilityType(), req.getBillingYear(), req.getBillingMonth())
                    .orElseGet(() -> UtilityMeterReading.builder()
                            .apartment(apt)
                            .period(period)
                            .utilityType(req.getUtilityType())
                            .billingYear(req.getBillingYear())
                            .billingMonth(req.getBillingMonth())
                            .build());

            if (entity.getStatus() == UtilityReadingStatus.BILLED || entity.getBilledInvoiceId() != null) {
                throw new BusinessException("Chỉ số căn hộ " + apt.getApartmentCode() + " đã lập hóa đơn, không thể chỉnh sửa");
            }

            if (entity.getPeriod() == null && period != null) {
                entity.setPeriod(period);
            }
            entity.setPreviousIndex(item.getPreviousIndex());
            entity.setCurrentIndex(item.getCurrentIndex());
            BigDecimal consumption = item.getCurrentIndex().subtract(item.getPreviousIndex());
            entity.setConsumption(consumption);
            entity.setNote(item.getNote() != null ? item.getNote().trim() : null);
            entity.setRecordedBy(actor);
            entity.setRecordedAt(now);
            if (entity.getAiMethod() == null) {
                entity.setAiMethod("MANUAL");
            }

            UtilityMeterAiService.AnomalyEvaluation anomaly = meterAiService.evaluateAnomaly(
                    apt.getId(), req.getUtilityType(), req.getBillingYear(), req.getBillingMonth(),
                    item.getPreviousIndex(), item.getCurrentIndex(), null);

            if (anomaly.flag()) {
                entity.setAnomalyFlag(true);
                entity.setAnomalyReason(anomaly.reason());
                entity.setStatus(UtilityReadingStatus.ANOMALY);
                entity.setConfirmedBy(null);
                entity.setConfirmedAt(null);
                clearTariffCalculation(entity);
            } else {
                entity.setAnomalyFlag(false);
                entity.setAnomalyReason(null);
                entity.setStatus(UtilityReadingStatus.CONFIRMED);
                entity.setConfirmedBy(actor);
                entity.setConfirmedAt(now);
                applyTariffCalculation(entity, effectiveTariff);
            }

            UtilityMeterReading persisted = readingRepository.save(entity);
            eventPublisher.publishEvent(new SyncChangeEvent("UTILITY_METER_READINGS", persisted.getId(), "UPSERT"));
            saved.add(toDto(persisted));
        }

        activityLogService.log(actor.getId(), actor.getUsername(), "SAVE_UTILITY_READINGS",
                "UTILITY", null,
                "Ghi nhận " + saved.size() + " chỉ số " + req.getUtilityType().name()
                        + " kỳ " + req.getBillingMonth() + "/" + req.getBillingYear());
        return saved;
    }

    @Transactional
    public UtilityDtos.MeterReadingRowDto technicianSubmitReading(UtilityDtos.TechnicianReadingRequest req) {
        User tech = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        Apartment apt = apartmentRepository.findByIdAndDeletedAtIsNull(req.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        UtilityBillingPeriod period = periodRepository
                .findByUtilityTypeAndBillingYearAndBillingMonth(req.getUtilityType(), req.getBillingYear(), req.getBillingMonth())
                .orElse(null);

        ensurePeriodEditable(period);

        UtilityMeterReading entity = readingRepository
                .findByApartmentIdAndUtilityTypeAndBillingYearAndBillingMonth(
                        apt.getId(), req.getUtilityType(), req.getBillingYear(), req.getBillingMonth())
                .orElseGet(() -> UtilityMeterReading.builder()
                        .apartment(apt)
                        .period(period)
                        .utilityType(req.getUtilityType())
                        .billingYear(req.getBillingYear())
                        .billingMonth(req.getBillingMonth())
                        .previousIndex(resolveSuggestedPreviousIndex(apt.getId(), req.getUtilityType(), req.getBillingYear(), req.getBillingMonth()))
                        .build());

        boolean assignedOnPeriod = period != null && period.getAssignedUser() != null
                && period.getAssignedUser().getId().equals(tech.getId());
        boolean assignedOnReading = entity.getAssignedTechnician() != null
                && entity.getAssignedTechnician().getId().equals(tech.getId());
        if (!assignedOnPeriod && !assignedOnReading) {
            throw new ForbiddenException("Bạn chưa được phân công ghi chỉ số cho kỳ hoặc căn hộ này");
        }
        if (entity.getStatus() == UtilityReadingStatus.BILLED || entity.getBilledInvoiceId() != null) {
            throw new BusinessException("Chỉ số căn hộ đã được lập hóa đơn, không thể cập nhật");
        }

        BigDecimal prev = req.getPreviousIndex() != null ? req.getPreviousIndex()
                : (entity.getPreviousIndex() != null ? entity.getPreviousIndex() : BigDecimal.ZERO);
        entity.setPreviousIndex(prev);
        entity.setCurrentIndex(req.getCurrentIndex());
        entity.setConsumption(req.getCurrentIndex().subtract(prev));
        entity.setNote(req.getNote() != null ? req.getNote().trim() : null);
        entity.setRecordedBy(tech);
        entity.setRecordedAt(LocalDateTime.now());
        if (entity.getAiMethod() == null) {
            entity.setAiMethod("TECHNICIAN_MANUAL");
        }

        UtilityMeterAiService.AnomalyEvaluation anomaly = meterAiService.evaluateAnomaly(
                apt.getId(), req.getUtilityType(), req.getBillingYear(), req.getBillingMonth(),
                prev, req.getCurrentIndex(), null);

        entity.setAnomalyFlag(anomaly.flag());
        entity.setAnomalyReason(anomaly.reason());
        entity.setStatus(anomaly.flag() ? UtilityReadingStatus.ANOMALY : UtilityReadingStatus.PENDING_CONFIRMATION);
        entity.setConfirmedBy(null);
        entity.setConfirmedAt(null);
        clearTariffCalculation(entity);

        entity = readingRepository.save(entity);
        eventPublisher.publishEvent(new SyncChangeEvent("UTILITY_METER_READINGS", entity.getId(), "UPSERT"));
        activityLogService.log(tech.getId(), tech.getUsername(), "TECH_SUBMIT_UTILITY_READING",
                "UTILITY_READING", entity.getId(),
                "KTV gửi chỉ số " + req.getUtilityType() + " " + apt.getApartmentCode() + ": " + req.getCurrentIndex());
        return toDto(entity);
    }

    @Transactional
    public UtilityDtos.MeterReadingRowDto confirmReading(Long readingId, UtilityDtos.ConfirmReadingRequest req) {
        UtilityMeterReading entity = readingRepository.findByIdWithDetails(readingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi chỉ số"));

        if (entity.getStatus() == UtilityReadingStatus.BILLED || entity.getBilledInvoiceId() != null) {
            throw new BusinessException("Chỉ số đã được lập hóa đơn, không thể xác nhận lại");
        }
        ensurePeriodEditable(entity.getPeriod());

        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        BigDecimal prev = req.getPreviousIndex() != null
                ? req.getPreviousIndex()
                : (entity.getPreviousIndex() != null ? entity.getPreviousIndex() : BigDecimal.ZERO);
        BigDecimal confirmed = req.getConfirmedIndex();
        BigDecimal consumption = confirmed.subtract(prev);

        if (consumption.compareTo(BigDecimal.ZERO) < 0) {
            if (!req.isResolveDecreaseAnomaly()) {
                throw new BusinessException("Chỉ số mới (" + confirmed.toPlainString()
                        + ") nhỏ hơn chỉ số cũ (" + prev.toPlainString()
                        + "). Vui lòng kiểm tra đồng hồ và đánh dấu xử lý bất thường trước khi xác nhận.");
            }
            if (req.getAnomalyResolutionNote() == null || req.getAnomalyResolutionNote().isBlank()) {
                throw new BusinessException("Vui lòng nhập lý do/biên bản xử lý khi xác nhận chỉ số giảm");
            }
            consumption = BigDecimal.ZERO;
            entity.setAnomalyFlag(true);
            entity.setAnomalyReason("Đã kiểm tra xử lý chỉ số giảm: " + req.getAnomalyResolutionNote().trim());
        } else {
            entity.setAnomalyFlag(false);
            entity.setAnomalyReason(null);
        }

        LocalDateTime now = LocalDateTime.now();
        entity.setPreviousIndex(prev);
        entity.setCurrentIndex(confirmed);
        entity.setConsumption(consumption);
        if (req.getNote() != null && !req.getNote().isBlank()) {
            entity.setNote(req.getNote().trim());
        }
        if (entity.getRecordedBy() == null) {
            entity.setRecordedBy(actor);
        }
        if (entity.getRecordedAt() == null) {
            entity.setRecordedAt(now);
        }
        entity.setConfirmedBy(actor);
        entity.setConfirmedAt(now);
        entity.setStatus(UtilityReadingStatus.CONFIRMED);

        UtilityTariff effectiveTariff = tariffService
                .resolveEffectiveTariff(entity.getUtilityType(), entity.getBillingYear(), entity.getBillingMonth())
                .orElse(null);
        applyTariffCalculation(entity, effectiveTariff);

        entity = readingRepository.save(entity);
        eventPublisher.publishEvent(new SyncChangeEvent("UTILITY_METER_READINGS", entity.getId(), "UPSERT"));
        activityLogService.log(actor.getId(), actor.getUsername(), "CONFIRM_UTILITY_READING",
                "UTILITY_READING", entity.getId(),
                "Xác nhận chỉ số " + entity.getUtilityType() + " căn hộ " + entity.getApartment().getApartmentCode()
                        + ": " + confirmed.toPlainString() + " (tiêu thụ " + consumption.toPlainString() + ")");
        return toDto(entity);
    }

    @Transactional
    public UtilityDtos.BillingPeriodResponse saveAndGeneratePeriod(UtilityDtos.BillingPeriodRequest req) {
        if (req.getEndDate().isBefore(req.getStartDate())) {
            throw new BusinessException("Ngày kết thúc kỳ ghi phải sau hoặc bằng ngày bắt đầu");
        }
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        User assignee = null;
        if (req.getAssignedUserId() != null) {
            assignee = userRepository.findByIdWithRoles(req.getAssignedUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân sự phụ trách"));
        }

        UtilityBillingPeriod period = periodRepository
                .findByUtilityTypeAndBillingYearAndBillingMonth(req.getUtilityType(), req.getBillingYear(), req.getBillingMonth())
                .orElseGet(() -> UtilityBillingPeriod.builder()
                        .utilityType(req.getUtilityType())
                        .billingYear(req.getBillingYear())
                        .billingMonth(req.getBillingMonth())
                        .createdBy(actor)
                        .autoGenerated(false)
                        .build());

        Long prevAssigneeId = period.getAssignedUser() != null ? period.getAssignedUser().getId() : null;
        period.setStartDate(req.getStartDate());
        period.setEndDate(req.getEndDate());
        period.setReminderAt(req.getReminderAt());
        period.setLockAt(req.getLockAt());
        period.setAssignedUser(assignee);
        period.setNote(req.getNote() != null ? req.getNote().trim() : null);
        period = periodRepository.save(period);

        int totalActive = populateMissingPeriodReadings(period);
        period.setTotalApartments(totalActive);
        period = periodRepository.save(period);

        if (assignee != null && !Objects.equals(prevAssigneeId, assignee.getId())) {
            notificationService.notifyUser(assignee,
                    "Phân công ghi chỉ số " + req.getUtilityType().name() + " kỳ " + req.getBillingMonth() + "/" + req.getBillingYear(),
                    "Bạn được giao phụ trách ghi chỉ số cho " + totalActive + " căn hộ (từ " + req.getStartDate() + " đến " + req.getEndDate() + ").",
                    NotificationType.SYSTEM, "UTILITY_PERIOD", period.getId());
        }

        activityLogService.log(actor.getId(), actor.getUsername(), "SAVE_UTILITY_PERIOD",
                "UTILITY_PERIOD", period.getId(),
                "Thiết lập kỳ ghi " + req.getUtilityType().name() + " " + req.getBillingMonth() + "/" + req.getBillingYear()
                        + " (" + totalActive + " căn hộ)");

        List<UtilityDtos.MeterReadingRowDto> rows = getPeriodReadings(req.getBillingYear(), req.getBillingMonth(), req.getUtilityType());
        return toPeriodDto(period, rows);
    }

    @Transactional
    public int autoGenerateMonthlyPeriods(LocalDate today) {
        int year = today.getYear();
        int month = today.getMonthValue();
        YearMonth ym = YearMonth.of(year, month);
        int generated = 0;

        for (UtilityType type : UtilityType.values()) {
            UtilityBillingPeriod period = periodRepository
                    .findByUtilityTypeAndBillingYearAndBillingMonth(type, year, month)
                    .orElseGet(() -> UtilityBillingPeriod.builder()
                            .utilityType(type)
                            .billingYear(year)
                            .billingMonth(month)
                            .startDate(ym.atDay(1))
                            .endDate(ym.atEndOfMonth())
                            .reminderAt(ym.atEndOfMonth().minusDays(3).atTime(8, 0))
                            .lockAt(ym.atEndOfMonth().atTime(23, 59))
                            .status(UtilityPeriodStatus.OPEN)
                            .autoGenerated(true)
                            .build());
            boolean isNew = period.getId() == null;
            period = periodRepository.save(period);
            int totalActive = populateMissingPeriodReadings(period);
            if (isNew || !Objects.equals(period.getTotalApartments(), totalActive)) {
                period.setTotalApartments(totalActive);
                periodRepository.save(period);
            }
            if (isNew) {
                generated++;
            }
        }
        return generated;
    }

    @Transactional
    public UtilityDtos.BillingPeriodResponse togglePeriodLock(Long periodId, boolean lock) {
        UtilityBillingPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kỳ ghi chỉ số"));
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        period.setStatus(lock ? UtilityPeriodStatus.LOCKED : UtilityPeriodStatus.OPEN);
        period = periodRepository.save(period);

        activityLogService.log(actor.getId(), actor.getUsername(), lock ? "LOCK_UTILITY_PERIOD" : "UNLOCK_UTILITY_PERIOD",
                "UTILITY_PERIOD", period.getId(),
                (lock ? "Khóa " : "Mở khóa ") + "kỳ ghi " + period.getUtilityType() + " " + period.getBillingMonth() + "/" + period.getBillingYear());

        List<UtilityDtos.MeterReadingRowDto> rows = getPeriodReadings(period.getBillingYear(), period.getBillingMonth(), period.getUtilityType());
        return toPeriodDto(period, rows);
    }

    @Transactional(readOnly = true)
    public List<UtilityDtos.BillingPeriodResponse> listPeriods() {
        return periodRepository.findAllWithAssigneeOrderByPeriodDesc().stream()
                .map(p -> {
                    List<UtilityMeterReading> readings = readingRepository.findByPeriodWithApartment(
                            p.getBillingYear(), p.getBillingMonth(), p.getUtilityType());
                    List<UtilityDtos.MeterReadingRowDto> dtos = readings.stream().map(this::toDto).toList();
                    return toPeriodDto(p, dtos);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UtilityDtos.MeterReadingRowDto> getTechnicianTasks(Integer year, Integer month, UtilityType utilityType) {
        Long techId = SecurityUtils.getCurrentUserId();
        return readingRepository.findTechnicianTasks(techId, year, month, utilityType).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UtilityDtos.MeterReadingRowDto> getMyReadings() {
        List<Long> aptIds = buildingService.getResidentActiveApartmentIds(SecurityUtils.getCurrentUserId());
        if (aptIds.isEmpty()) {
            return List.of();
        }
        return readingRepository.findByApartmentIdsOrderByPeriodDesc(aptIds).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public UtilityDtos.UtilityReportDto getUtilityReport(int year, int month, UtilityType utilityType) {
        List<UtilityDtos.MeterReadingRowDto> elecRows = getPeriodReadings(year, month, UtilityType.ELECTRICITY);
        List<UtilityDtos.MeterReadingRowDto> waterRows = getPeriodReadings(year, month, UtilityType.WATER);

        BigDecimal totalElecCons = elecRows.stream()
                .map(r -> r.getConsumption() != null ? r.getConsumption() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalWaterCons = waterRows.stream()
                .map(r -> r.getConsumption() != null ? r.getConsumption() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalElecAmt = elecRows.stream()
                .map(r -> r.getCalculatedTotalAmount() != null ? r.getCalculatedTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalWaterAmt = waterRows.stream()
                .map(r -> r.getCalculatedTotalAmount() != null ? r.getCalculatedTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<UtilityDtos.MeterReadingRowDto> targetRows = utilityType == UtilityType.WATER ? waterRows : elecRows;

        Map<Integer, List<UtilityDtos.MeterReadingRowDto>> byFloor = targetRows.stream()
                .filter(r -> r.getFloorNumber() != null)
                .collect(Collectors.groupingBy(UtilityDtos.MeterReadingRowDto::getFloorNumber, TreeMap::new, Collectors.toList()));
        List<UtilityDtos.FloorConsumptionDto> floorSummaries = byFloor.entrySet().stream()
                .map(e -> UtilityDtos.FloorConsumptionDto.builder()
                        .floorNumber(e.getKey())
                        .apartmentCount(e.getValue().size())
                        .totalConsumption(e.getValue().stream()
                                .map(r -> r.getConsumption() != null ? r.getConsumption() : BigDecimal.ZERO)
                                .reduce(BigDecimal.ZERO, BigDecimal::add))
                        .totalAmount(e.getValue().stream()
                                .map(r -> r.getCalculatedTotalAmount() != null ? r.getCalculatedTotalAmount() : BigDecimal.ZERO)
                                .reduce(BigDecimal.ZERO, BigDecimal::add))
                        .build())
                .toList();

        YearMonth targetYm = YearMonth.of(year, month);
        YearMonth startYm = targetYm.minusMonths(5);
        List<UtilityMeterReading> history = readingRepository.findSincePeriod(null, startYm.getYear(), startYm.getMonthValue());
        Map<String, UtilityDtos.MonthlyConsumptionDto> monthlyMap = new LinkedHashMap<>();
        for (int i = 0; i < 6; i++) {
            YearMonth ym = startYm.plusMonths(i);
            String key = String.format("%02d/%d", ym.getMonthValue(), ym.getYear());
            monthlyMap.put(key, UtilityDtos.MonthlyConsumptionDto.builder()
                    .period(key)
                    .billingYear(ym.getYear())
                    .billingMonth(ym.getMonthValue())
                    .electricityConsumption(BigDecimal.ZERO)
                    .waterConsumption(BigDecimal.ZERO)
                    .electricityAmount(BigDecimal.ZERO)
                    .waterAmount(BigDecimal.ZERO)
                    .build());
        }
        for (UtilityMeterReading r : history) {
            if (r.getBillingYear() > year || (r.getBillingYear() == year && r.getBillingMonth() > month)) {
                continue;
            }
            String key = String.format("%02d/%d", r.getBillingMonth(), r.getBillingYear());
            UtilityDtos.MonthlyConsumptionDto bucket = monthlyMap.get(key);
            if (bucket == null) continue;
            BigDecimal cons = r.getConsumption() != null ? r.getConsumption() : BigDecimal.ZERO;
            BigDecimal amt = r.getCalculatedTotalAmount() != null ? r.getCalculatedTotalAmount() : BigDecimal.ZERO;
            if (r.getUtilityType() == UtilityType.ELECTRICITY) {
                bucket.setElectricityConsumption(bucket.getElectricityConsumption().add(cons));
                bucket.setElectricityAmount(bucket.getElectricityAmount().add(amt));
            } else {
                bucket.setWaterConsumption(bucket.getWaterConsumption().add(cons));
                bucket.setWaterAmount(bucket.getWaterAmount().add(amt));
            }
        }

        return UtilityDtos.UtilityReportDto.builder()
                .utilityType(utilityType)
                .billingYear(year)
                .billingMonth(month)
                .totalElectricityConsumption(totalElecCons)
                .totalWaterConsumption(totalWaterCons)
                .totalElectricityAmount(totalElecAmt)
                .totalWaterAmount(totalWaterAmt)
                .apartmentRows(targetRows)
                .floorSummaries(floorSummaries)
                .monthlyComparison(new ArrayList<>(monthlyMap.values()))
                .build();
    }

    @Transactional(readOnly = true)
    public byte[] exportUtilityReportXlsx(int year, int month, UtilityType utilityType) {
        List<UtilityDtos.MeterReadingRowDto> rows = getPeriodReadings(year, month, utilityType);
        List<String> headers = List.of(
                "Can ho", "Tang", "Loai", "Ky", "Chi so cu", "Chi so moi", "Tieu thu",
                "Trang thai", "Bieu gia", "Tam tinh (VND)", "VAT (VND)", "Phu phi (VND)", "Tong tien (VND)", "Nguoi xac nhan"
        );
        List<List<Object>> excelRows = rows.stream()
                .map(r -> List.<Object>of(
                        r.getApartmentCode(),
                        r.getFloorNumber() != null ? r.getFloorNumber() : "",
                        r.getUtilityType().name(),
                        r.getBillingMonth() + "/" + r.getBillingYear(),
                        r.getPreviousIndex() != null ? r.getPreviousIndex() : BigDecimal.ZERO,
                        r.getCurrentIndex() != null ? r.getCurrentIndex() : "",
                        r.getConsumption() != null ? r.getConsumption() : BigDecimal.ZERO,
                        r.getStatus() != null ? r.getStatus().name() : "",
                        r.getTariffCodeSnapshot() != null ? r.getTariffCodeSnapshot() : "",
                        r.getCalculatedSubtotal() != null ? r.getCalculatedSubtotal() : BigDecimal.ZERO,
                        r.getCalculatedVatAmount() != null ? r.getCalculatedVatAmount() : BigDecimal.ZERO,
                        r.getCalculatedSurchargeAmount() != null ? r.getCalculatedSurchargeAmount() : BigDecimal.ZERO,
                        r.getCalculatedTotalAmount() != null ? r.getCalculatedTotalAmount() : BigDecimal.ZERO,
                        r.getConfirmedByName() != null ? r.getConfirmedByName() : ""
                ))
                .toList();
        return excelExportService.exportSheet("ChiSo_" + utilityType.name() + "_" + month + "_" + year, headers, excelRows);
    }

    private int populateMissingPeriodReadings(UtilityBillingPeriod period) {
        List<Apartment> apartments = apartmentRepository.findAll().stream()
                .filter(a -> a.getDeletedAt() == null)
                .sorted(Comparator.comparing(Apartment::getApartmentCode))
                .toList();
        Map<Long, UtilityMeterReading> existingByApt = readingRepository
                .findByPeriodWithApartment(period.getBillingYear(), period.getBillingMonth(), period.getUtilityType())
                .stream()
                .collect(Collectors.toMap(r -> r.getApartment().getId(), Function.identity(), (a, b) -> a));

        List<UtilityMeterReading> toSave = new ArrayList<>();
        for (Apartment apt : apartments) {
            UtilityMeterReading existing = existingByApt.get(apt.getId());
            if (existing == null) {
                BigDecimal prev = resolveSuggestedPreviousIndex(
                        apt.getId(), period.getUtilityType(), period.getBillingYear(), period.getBillingMonth());
                toSave.add(UtilityMeterReading.builder()
                        .apartment(apt)
                        .period(period)
                        .utilityType(period.getUtilityType())
                        .billingYear(period.getBillingYear())
                        .billingMonth(period.getBillingMonth())
                        .previousIndex(prev)
                        .currentIndex(null)
                        .consumption(BigDecimal.ZERO)
                        .status(UtilityReadingStatus.NOT_RECORDED)
                        .assignedTechnician(period.getAssignedUser())
                        .build());
            } else {
                boolean dirty = false;
                if (existing.getPeriod() == null) {
                    existing.setPeriod(period);
                    dirty = true;
                }
                if (existing.getAssignedTechnician() == null && period.getAssignedUser() != null) {
                    existing.setAssignedTechnician(period.getAssignedUser());
                    dirty = true;
                }
                if (dirty) {
                    toSave.add(existing);
                }
            }
        }
        if (!toSave.isEmpty()) {
            readingRepository.saveAll(toSave);
        }
        return apartments.size();
    }

    private BigDecimal resolveSuggestedPreviousIndex(Long apartmentId, UtilityType utilityType, int year, int month) {
        List<UtilityMeterReading> previousList = readingRepository.findRecordedBefore(apartmentId, utilityType, year, month);
        if (!previousList.isEmpty() && previousList.get(0).getCurrentIndex() != null) {
            return previousList.get(0).getCurrentIndex();
        }
        return BigDecimal.ZERO;
    }

    private void ensurePeriodEditable(UtilityBillingPeriod period) {
        if (period != null && period.getStatus() != UtilityPeriodStatus.OPEN && !SecurityUtils.hasRole(RoleCode.ADMIN)) {
            throw new BusinessException("Kỳ ghi chỉ số " + period.getBillingMonth() + "/" + period.getBillingYear() + " đã bị khóa");
        }
    }

    private void applyTariffCalculation(UtilityMeterReading entity, UtilityTariff tariff) {
        if (tariff == null) {
            clearTariffCalculation(entity);
            return;
        }
        UtilityDtos.CostCalculationDto calc = tariffService.calculateCost(entity.getConsumption(), tariff);
        entity.setTariffId(calc.getTariffId());
        entity.setTariffCodeSnapshot(calc.getTariffCode());
        entity.setTariffBreakdownJson(calc.getBreakdownJson());
        entity.setCalculatedSubtotal(calc.getSubtotal());
        entity.setCalculatedVatAmount(calc.getVatAmount());
        entity.setCalculatedSurchargeAmount(calc.getSurchargeAmount());
        entity.setCalculatedTotalAmount(calc.getTotalAmount());
    }

    private void clearTariffCalculation(UtilityMeterReading entity) {
        entity.setTariffId(null);
        entity.setTariffCodeSnapshot(null);
        entity.setTariffBreakdownJson(null);
        entity.setCalculatedSubtotal(null);
        entity.setCalculatedVatAmount(null);
        entity.setCalculatedSurchargeAmount(null);
        entity.setCalculatedTotalAmount(null);
    }

    private UtilityDtos.BillingPeriodResponse toPeriodDto(UtilityBillingPeriod p, List<UtilityDtos.MeterReadingRowDto> rows) {
        long recorded = rows.stream().filter(r -> r.getCurrentIndex() != null).count();
        long confirmed = rows.stream().filter(r -> r.getStatus() == UtilityReadingStatus.CONFIRMED || r.getStatus() == UtilityReadingStatus.BILLED).count();
        long anomaly = rows.stream().filter(r -> r.getStatus() == UtilityReadingStatus.ANOMALY).count();
        long billed = rows.stream().filter(r -> r.getStatus() == UtilityReadingStatus.BILLED).count();
        return UtilityDtos.BillingPeriodResponse.builder()
                .id(p.getId())
                .utilityType(p.getUtilityType())
                .billingMonth(p.getBillingMonth())
                .billingYear(p.getBillingYear())
                .startDate(p.getStartDate())
                .endDate(p.getEndDate())
                .reminderAt(p.getReminderAt())
                .lockAt(p.getLockAt())
                .assignedUserId(p.getAssignedUser() != null ? p.getAssignedUser().getId() : null)
                .assignedUserName(p.getAssignedUser() != null ? p.getAssignedUser().getFullName() : null)
                .status(p.getStatus())
                .totalApartments(p.getTotalApartments())
                .autoGenerated(p.isAutoGenerated())
                .note(p.getNote())
                .recordedCount(recorded)
                .confirmedCount(confirmed)
                .anomalyCount(anomaly)
                .billedCount(billed)
                .createdAt(p.getCreatedAt())
                .build();
    }

    public UtilityDtos.MeterReadingRowDto toDto(UtilityMeterReading r) {
        return UtilityDtos.MeterReadingRowDto.builder()
                .readingId(r.getId())
                .periodId(r.getPeriod() != null ? r.getPeriod().getId() : null)
                .apartmentId(r.getApartment().getId())
                .apartmentCode(r.getApartment().getApartmentCode())
                .buildingName(r.getApartment().getBuilding() != null ? r.getApartment().getBuilding().getName() : null)
                .floorNumber(r.getApartment().getFloorNumber())
                .utilityType(r.getUtilityType())
                .billingMonth(r.getBillingMonth())
                .billingYear(r.getBillingYear())
                .previousIndex(r.getPreviousIndex())
                .currentIndex(r.getCurrentIndex())
                .consumption(r.getConsumption())
                .status(r.getStatus() != null ? r.getStatus()
                        : (r.getCurrentIndex() != null ? UtilityReadingStatus.CONFIRMED : UtilityReadingStatus.NOT_RECORDED))
                .note(r.getNote())
                .meterImageUrl(r.getMeterImageUrl())
                .aiDetectedIndex(r.getAiDetectedIndex())
                .aiDetectedUtilityType(r.getAiDetectedUtilityType())
                .aiConfidence(r.getAiConfidence())
                .aiModel(r.getAiModel())
                .aiMethod(r.getAiMethod())
                .aiDetectedAt(r.getAiDetectedAt())
                .aiImageQuality(r.getAiImageQuality())
                .aiRawNote(r.getAiRawNote())
                .anomalyFlag(r.isAnomalyFlag())
                .anomalyReason(r.getAnomalyReason())
                .recordedByName(r.getRecordedBy() != null ? r.getRecordedBy().getFullName() : null)
                .recordedAt(r.getRecordedAt())
                .confirmedByName(r.getConfirmedBy() != null ? r.getConfirmedBy().getFullName() : null)
                .confirmedAt(r.getConfirmedAt())
                .assignedTechnicianId(r.getAssignedTechnician() != null ? r.getAssignedTechnician().getId() : null)
                .assignedTechnicianName(r.getAssignedTechnician() != null ? r.getAssignedTechnician().getFullName() : null)
                .tariffId(r.getTariffId())
                .tariffCodeSnapshot(r.getTariffCodeSnapshot())
                .tariffBreakdownJson(r.getTariffBreakdownJson())
                .calculatedSubtotal(r.getCalculatedSubtotal())
                .calculatedVatAmount(r.getCalculatedVatAmount())
                .calculatedSurchargeAmount(r.getCalculatedSurchargeAmount())
                .calculatedTotalAmount(r.getCalculatedTotalAmount())
                .billedInvoiceId(r.getBilledInvoiceId())
                .billedAt(r.getBilledAt())
                .recorded(r.getCurrentIndex() != null)
                .build();
    }
}
