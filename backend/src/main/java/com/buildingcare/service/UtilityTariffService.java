package com.buildingcare.service;

import com.buildingcare.dto.finance.UtilityDtos;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UtilityTariff;
import com.buildingcare.entity.UtilityTariffHistory;
import com.buildingcare.entity.UtilityTariffTier;
import com.buildingcare.entity.enums.TariffPricingMethod;
import com.buildingcare.entity.enums.UtilityType;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.repository.UtilityTariffHistoryRepository;
import com.buildingcare.repository.UtilityTariffRepository;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.integrations.SyncChangeEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UtilityTariffService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final UtilityTariffRepository tariffRepository;
    private final UtilityTariffHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<UtilityDtos.TariffResponse> listTariffs() {
        return tariffRepository.findAllWithTiersOrderByEffective().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UtilityDtos.TariffHistoryDto> getHistory(Long tariffId) {
        List<UtilityTariffHistory> list = tariffId != null
                ? historyRepository.findByTariffIdOrderByCreatedAtDesc(tariffId)
                : historyRepository.findTop50ByOrderByCreatedAtDesc();
        return list.stream()
                .map(h -> UtilityDtos.TariffHistoryDto.builder()
                        .id(h.getId())
                        .tariffId(h.getTariffId())
                        .tariffCode(h.getTariffCode())
                        .action(h.getAction())
                        .snapshotJson(h.getSnapshotJson())
                        .changedByName(h.getChangedByName())
                        .note(h.getNote())
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional
    public UtilityDtos.TariffResponse createTariff(UtilityDtos.TariffRequest req) {
        String code = req.getCode().trim().toUpperCase();
        if (tariffRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Mã biểu giá " + code + " đã tồn tại");
        }
        validateTariffRequest(req);
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        UtilityTariff tariff = UtilityTariff.builder()
                .code(code)
                .name(req.getName().trim())
                .utilityType(req.getUtilityType())
                .pricingMethod(req.getPricingMethod())
                .fixedUnitPrice(req.getPricingMethod() == TariffPricingMethod.FLAT ? req.getFixedUnitPrice() : null)
                .vatPercent(zeroIfNull(req.getVatPercent()))
                .surchargePercent(zeroIfNull(req.getSurchargePercent()))
                .surchargeFixed(zeroIfNull(req.getSurchargeFixed()))
                .effectiveFrom(req.getEffectiveFrom())
                .effectiveTo(req.getEffectiveTo())
                .active(req.getActive() == null || req.getActive())
                .description(trimOrNull(req.getDescription()))
                .createdBy(actor)
                .updatedBy(actor)
                .build();

        applyTiers(tariff, req);
        tariff = tariffRepository.save(tariff);

        recordHistory(tariff, "CREATE", actor, req.getChangeNote() != null ? req.getChangeNote() : "Tạo mới biểu giá");
        activityLogService.log(actor.getId(), actor.getUsername(), "CREATE_UTILITY_TARIFF",
                "UTILITY_TARIFF", tariff.getId(), "Tạo biểu giá " + code + " (" + tariff.getUtilityType() + ")");
        eventPublisher.publishEvent(new SyncChangeEvent("UTILITY_TARIFFS", tariff.getId(), "UPSERT"));
        return toDto(tariff);
    }

    @Transactional
    public UtilityDtos.TariffResponse updateTariff(Long id, UtilityDtos.TariffRequest req) {
        UtilityTariff tariff = tariffRepository.findByIdWithTiers(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy biểu giá"));
        String code = req.getCode().trim().toUpperCase();
        if (tariffRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ConflictException("Mã biểu giá " + code + " đã tồn tại");
        }
        validateTariffRequest(req);
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        tariff.setCode(code);
        tariff.setName(req.getName().trim());
        tariff.setUtilityType(req.getUtilityType());
        tariff.setPricingMethod(req.getPricingMethod());
        tariff.setFixedUnitPrice(req.getPricingMethod() == TariffPricingMethod.FLAT ? req.getFixedUnitPrice() : null);
        tariff.setVatPercent(zeroIfNull(req.getVatPercent()));
        tariff.setSurchargePercent(zeroIfNull(req.getSurchargePercent()));
        tariff.setSurchargeFixed(zeroIfNull(req.getSurchargeFixed()));
        tariff.setEffectiveFrom(req.getEffectiveFrom());
        tariff.setEffectiveTo(req.getEffectiveTo());
        if (req.getActive() != null) {
            tariff.setActive(req.getActive());
        }
        tariff.setDescription(trimOrNull(req.getDescription()));
        tariff.setUpdatedBy(actor);

        applyTiers(tariff, req);
        tariff = tariffRepository.save(tariff);

        recordHistory(tariff, "UPDATE", actor,
                req.getChangeNote() != null ? req.getChangeNote() : "Cập nhật biểu giá (không ảnh hưởng hóa đơn đã phát hành)");
        activityLogService.log(actor.getId(), actor.getUsername(), "UPDATE_UTILITY_TARIFF",
                "UTILITY_TARIFF", tariff.getId(), "Cập nhật biểu giá " + code);
        eventPublisher.publishEvent(new SyncChangeEvent("UTILITY_TARIFFS", tariff.getId(), "UPSERT"));
        return toDto(tariff);
    }

    @Transactional
    public UtilityDtos.TariffResponse toggleTariffStatus(Long id, boolean active) {
        UtilityTariff tariff = tariffRepository.findByIdWithTiers(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy biểu giá"));
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        tariff.setActive(active);
        tariff.setUpdatedBy(actor);
        tariff = tariffRepository.save(tariff);

        String action = active ? "ACTIVATE" : "DEACTIVATE";
        recordHistory(tariff, action, actor, active ? "Kích hoạt áp dụng biểu giá" : "Ngừng áp dụng biểu giá");
        activityLogService.log(actor.getId(), actor.getUsername(), action + "_UTILITY_TARIFF",
                "UTILITY_TARIFF", tariff.getId(), (active ? "Kích hoạt " : "Ngừng áp dụng ") + tariff.getCode());
        eventPublisher.publishEvent(new SyncChangeEvent("UTILITY_TARIFFS", tariff.getId(), "UPSERT"));
        return toDto(tariff);
    }

    @Transactional(readOnly = true)
    public Optional<UtilityTariff> resolveEffectiveTariff(UtilityType utilityType, int billingYear, int billingMonth) {
        LocalDate periodEndDate = LocalDate.of(billingYear, billingMonth, 1).withDayOfMonth(
                LocalDate.of(billingYear, billingMonth, 1).lengthOfMonth());
        List<UtilityTariff> candidates = tariffRepository.findEffectiveTariffs(utilityType, periodEndDate);
        if (!candidates.isEmpty()) {
            return Optional.of(candidates.get(0));
        }
        // Also check start of month in case tariff ended mid-month
        LocalDate periodStartDate = LocalDate.of(billingYear, billingMonth, 1);
        List<UtilityTariff> startCandidates = tariffRepository.findEffectiveTariffs(utilityType, periodStartDate);
        return startCandidates.isEmpty() ? Optional.empty() : Optional.of(startCandidates.get(0));
    }

    public UtilityDtos.CostCalculationDto calculateCost(BigDecimal rawConsumption, UtilityTariff tariff) {
        BigDecimal consumption = rawConsumption != null && rawConsumption.compareTo(BigDecimal.ZERO) > 0
                ? rawConsumption
                : BigDecimal.ZERO;

        List<UtilityDtos.TierCalculationLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        if (tariff.getPricingMethod() == TariffPricingMethod.FLAT) {
            BigDecimal rate = zeroIfNull(tariff.getFixedUnitPrice());
            subtotal = consumption.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            lines.add(UtilityDtos.TierCalculationLine.builder()
                    .tierOrder(1)
                    .label("Đơn giá cố định")
                    .fromUnits(BigDecimal.ZERO)
                    .toUnits(null)
                    .unitsUsed(consumption)
                    .unitPrice(rate)
                    .amount(subtotal)
                    .build());
        } else {
            List<UtilityTariffTier> sortedTiers = tariff.getTiers().stream()
                    .sorted(Comparator.comparingInt(UtilityTariffTier::getTierOrder))
                    .toList();
            BigDecimal remaining = consumption;
            for (UtilityTariffTier tier : sortedTiers) {
                if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                    break;
                }
                BigDecimal used;
                if (tier.getMaxUnits() != null) {
                    BigDecimal tierCapacity = tier.getMaxUnits().subtract(tier.getMinUnits());
                    if (tierCapacity.compareTo(BigDecimal.ZERO) <= 0) {
                        continue;
                    }
                    used = remaining.min(tierCapacity);
                } else {
                    used = remaining;
                }
                if (used.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal tierAmount = used.multiply(tier.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
                    subtotal = subtotal.add(tierAmount);
                    lines.add(UtilityDtos.TierCalculationLine.builder()
                            .tierOrder(tier.getTierOrder())
                            .label(tier.getLabel() != null && !tier.getLabel().isBlank()
                                    ? tier.getLabel()
                                    : "Bậc " + tier.getTierOrder())
                            .fromUnits(tier.getMinUnits())
                            .toUnits(tier.getMaxUnits())
                            .unitsUsed(used)
                            .unitPrice(tier.getUnitPrice())
                            .amount(tierAmount)
                            .build());
                    remaining = remaining.subtract(used);
                }
            }
        }

        BigDecimal vatPercent = zeroIfNull(tariff.getVatPercent());
        BigDecimal surchargePercent = zeroIfNull(tariff.getSurchargePercent());
        BigDecimal surchargeFixed = consumption.compareTo(BigDecimal.ZERO) > 0
                ? zeroIfNull(tariff.getSurchargeFixed())
                : BigDecimal.ZERO;

        BigDecimal vatAmount = subtotal.multiply(vatPercent).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal surchargePercentAmt = subtotal.multiply(surchargePercent).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal surchargeAmount = surchargePercentAmt.add(surchargeFixed).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(vatAmount).add(surchargeAmount).setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> breakdownMap = new LinkedHashMap<>();
        breakdownMap.put("tariffCode", tariff.getCode());
        breakdownMap.put("tariffName", tariff.getName());
        breakdownMap.put("pricingMethod", tariff.getPricingMethod().name());
        breakdownMap.put("consumption", consumption);
        breakdownMap.put("subtotal", subtotal);
        breakdownMap.put("vatPercent", vatPercent);
        breakdownMap.put("vatAmount", vatAmount);
        breakdownMap.put("surchargePercent", surchargePercent);
        breakdownMap.put("surchargeFixed", surchargeFixed);
        breakdownMap.put("surchargeAmount", surchargeAmount);
        breakdownMap.put("totalAmount", total);
        breakdownMap.put("tiers", lines);

        String breakdownJson;
        try {
            breakdownJson = objectMapper.writeValueAsString(breakdownMap);
        } catch (JsonProcessingException ex) {
            breakdownJson = "{}";
        }

        return UtilityDtos.CostCalculationDto.builder()
                .tariffId(tariff.getId())
                .tariffCode(tariff.getCode())
                .tariffName(tariff.getName())
                .pricingMethod(tariff.getPricingMethod())
                .consumption(consumption)
                .subtotal(subtotal)
                .vatPercent(vatPercent)
                .vatAmount(vatAmount)
                .surchargePercent(surchargePercent)
                .surchargeFixed(surchargeFixed)
                .surchargeAmount(surchargeAmount)
                .totalAmount(total)
                .tierLines(lines)
                .breakdownJson(breakdownJson)
                .build();
    }

    public UtilityDtos.TariffResponse toDto(UtilityTariff t) {
        List<UtilityDtos.TariffTierDto> tierDtos = t.getTiers() == null
                ? List.of()
                : t.getTiers().stream()
                        .sorted(Comparator.comparingInt(UtilityTariffTier::getTierOrder))
                        .map(tier -> UtilityDtos.TariffTierDto.builder()
                                .id(tier.getId())
                                .tierOrder(tier.getTierOrder())
                                .label(tier.getLabel())
                                .minUnits(tier.getMinUnits())
                                .maxUnits(tier.getMaxUnits())
                                .unitPrice(tier.getUnitPrice())
                                .build())
                        .toList();
        return UtilityDtos.TariffResponse.builder()
                .id(t.getId())
                .code(t.getCode())
                .name(t.getName())
                .utilityType(t.getUtilityType())
                .pricingMethod(t.getPricingMethod())
                .fixedUnitPrice(t.getFixedUnitPrice())
                .vatPercent(t.getVatPercent())
                .surchargePercent(t.getSurchargePercent())
                .surchargeFixed(t.getSurchargeFixed())
                .effectiveFrom(t.getEffectiveFrom())
                .effectiveTo(t.getEffectiveTo())
                .active(t.isActive())
                .description(t.getDescription())
                .createdByName(t.getCreatedBy() != null ? t.getCreatedBy().getFullName() : null)
                .updatedByName(t.getUpdatedBy() != null ? t.getUpdatedBy().getFullName() : null)
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .tiers(tierDtos)
                .build();
    }

    private void validateTariffRequest(UtilityDtos.TariffRequest req) {
        if (req.getEffectiveTo() != null && req.getEffectiveTo().isBefore(req.getEffectiveFrom())) {
            throw new BusinessException("Ngày kết thúc hiệu lực không được trước ngày bắt đầu");
        }
        if (req.getPricingMethod() == TariffPricingMethod.FLAT) {
            if (req.getFixedUnitPrice() == null || req.getFixedUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException("Biểu giá đơn giá cố định phải nhập đơn giá >= 0");
            }
        } else {
            if (req.getTiers() == null || req.getTiers().isEmpty()) {
                throw new BusinessException("Biểu giá bậc thang phải có ít nhất một bậc tiêu thụ");
            }
            List<UtilityDtos.TariffTierInput> sorted = req.getTiers().stream()
                    .sorted(Comparator.comparingInt(UtilityDtos.TariffTierInput::getTierOrder))
                    .toList();
            BigDecimal expectedMin = BigDecimal.ZERO;
            for (int i = 0; i < sorted.size(); i++) {
                UtilityDtos.TariffTierInput t = sorted.get(i);
                if (t.getMinUnits().compareTo(expectedMin) != 0) {
                    throw new BusinessException("Mức đầu của bậc " + (i + 1) + " phải nối tiếp từ " + expectedMin.toPlainString());
                }
                if (t.getMaxUnits() != null) {
                    if (t.getMaxUnits().compareTo(t.getMinUnits()) <= 0) {
                        throw new BusinessException("Mức cuối của bậc " + (i + 1) + " phải lớn hơn mức đầu");
                    }
                    expectedMin = t.getMaxUnits();
                } else if (i < sorted.size() - 1) {
                    throw new BusinessException("Chỉ bậc cuối cùng mới được bỏ trống mức trần (trở lên)");
                }
            }
        }
    }

    private void applyTiers(UtilityTariff tariff, UtilityDtos.TariffRequest req) {
        tariff.getTiers().clear();
        if (req.getPricingMethod() == TariffPricingMethod.TIERED && req.getTiers() != null) {
            List<UtilityDtos.TariffTierInput> sorted = req.getTiers().stream()
                    .sorted(Comparator.comparingInt(UtilityDtos.TariffTierInput::getTierOrder))
                    .toList();
            int order = 1;
            for (UtilityDtos.TariffTierInput input : sorted) {
                tariff.getTiers().add(UtilityTariffTier.builder()
                        .tariff(tariff)
                        .tierOrder(order++)
                        .label(trimOrNull(input.getLabel()) != null ? input.getLabel().trim() : "Bậc " + (order - 1))
                        .minUnits(input.getMinUnits())
                        .maxUnits(input.getMaxUnits())
                        .unitPrice(input.getUnitPrice())
                        .build());
            }
        }
    }

    private void recordHistory(UtilityTariff tariff, String action, User actor, String note) {
        String snapshot;
        try {
            snapshot = objectMapper.writeValueAsString(toDto(tariff));
        } catch (JsonProcessingException ex) {
            snapshot = "{}";
        }
        historyRepository.save(UtilityTariffHistory.builder()
                .tariffId(tariff.getId())
                .tariffCode(tariff.getCode())
                .action(action)
                .snapshotJson(snapshot)
                .changedBy(actor)
                .changedByName(actor.getFullName())
                .note(trimOrNull(note))
                .build());
    }

    private BigDecimal zeroIfNull(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private String trimOrNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
