package com.buildingcare.service.hvac;

import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.HvacAiRecommendation;
import com.buildingcare.entity.HvacSensorData;
import com.buildingcare.entity.enums.HvacOperatingStatus;
import com.buildingcare.entity.enums.HvacRecommendationStatus;
import com.buildingcare.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.*;

@Service
@RequiredArgsConstructor
public class HvacDashboardService {

    public static final String SIMULATED_SAVINGS_NOTE =
            "Giá trị ước tính từ mô phỏng, không phải số liệu thực tế";

    private final HvacEquipmentRepository equipmentRepository;
    private final HvacMaintenancePlanRepository maintenancePlanRepository;
    private final HvacAiRecommendationRepository recommendationRepository;
    private final HvacOperationHistoryRepository operationHistoryRepository;
    private final HvacSensorDataRepository sensorDataRepository;
    private final HvacAnomalyRepository anomalyRepository;
    private final HvacSimulationService simulationService;
    private final HvacAnomalyService anomalyService;

    @Transactional(readOnly = true)
    public HvacDtos.DashboardResponse getDashboard(int historyLimit, String period) {
        HvacDtos.SimulationStateResponse simState = simulationService.getCurrentState();
        Long simId = simState.getId();

        long total = equipmentRepository.countByDeletedAtIsNull();
        long running = equipmentRepository.countByOperatingStatusAndDeletedAtIsNull(HvacOperatingStatus.RUNNING);
        long stopped = equipmentRepository.countByOperatingStatusAndDeletedAtIsNull(HvacOperatingStatus.STOPPED);
        long warning = equipmentRepository.countByOperatingStatusAndDeletedAtIsNull(HvacOperatingStatus.WARNING);
        long fault = equipmentRepository.countByOperatingStatusAndDeletedAtIsNull(HvacOperatingStatus.FAULT);
        long maintenance = equipmentRepository.countByOperatingStatusAndDeletedAtIsNull(HvacOperatingStatus.MAINTENANCE);

        List<HvacDtos.AnomalyResponse> openAnomalies = anomalyService.listOpenAnomalies(simId);
        List<HvacDtos.AnomalyResponse> recentAnomalies = anomalyRepository
                .findBySimulationIdOrderByDetectedAtDesc(simId, PageRequest.of(0, 12))
                .getContent().stream()
                .map(HvacAnomalyService::toDto)
                .toList();
        long upcomingMaint = maintenancePlanRepository.findDueOrUpcoming(LocalDate.now().plusDays(7)).size();

        List<HvacDtos.SensorDataResponse> history = simulationService.getSensorHistory(historyLimit, null, null);
        List<HvacDtos.AiRecommendationResponse> recs = recommendationRepository
                .findTop20BySimulationIdOrderByCreatedAtDesc(simId).stream()
                .limit(8)
                .map(HvacAiService::toRecommendationDto)
                .toList();
        List<HvacDtos.OperationHistoryResponse> ops = operationHistoryRepository
                .findTop20BySimulationIdOrderByCreatedAtDesc(simId).stream()
                .limit(8)
                .map(HvacAiService::toOperationHistoryDto)
                .toList();

        HvacDtos.ManagerAnalyticsResponse analytics = buildAnalytics(simId, simState, period, recentAnomalies);

        return HvacDtos.DashboardResponse.builder()
                .totalEquipment(total)
                .runningEquipment(running)
                .stoppedEquipment(stopped)
                .warningEquipment(warning)
                .faultEquipment(fault)
                .maintenanceEquipment(maintenance)
                .openAnomaliesCount(openAnomalies.size())
                .upcomingMaintenanceCount(upcomingMaint)
                .energyPeriod(analytics.getPeriod())
                .dailyEnergyKwh(analytics.getDailyEnergyKwh())
                .weeklyEnergyKwh(analytics.getWeeklyEnergyKwh())
                .monthlyEnergyKwh(analytics.getMonthlyEnergyKwh())
                .energySeries(analytics.getEnergySeries())
                .aiTotalRecommendations(analytics.getAiTotalRecommendations())
                .aiAppliedRecommendations(analytics.getAiAppliedRecommendations())
                .aiRejectedRecommendations(analytics.getAiRejectedRecommendations())
                .aiOptimizationEfficiencyPct(analytics.getAiOptimizationEfficiencyPct())
                .estimatedEnergySavedKwh(analytics.getEstimatedEnergySavedKwh())
                .energySavingsNote(analytics.getEnergySavingsNote())
                .airQualityLabel(analytics.getAirQualityLabel())
                .simulationState(simState)
                .sensorHistory(history)
                .recentRecommendations(recs)
                .openAnomalies(openAnomalies)
                .recentAnomalies(recentAnomalies)
                .recentOperations(ops)
                .build();
    }

    @Transactional(readOnly = true)
    public HvacDtos.ManagerAnalyticsResponse getManagerAnalytics(String period) {
        HvacDtos.SimulationStateResponse simState = simulationService.getCurrentState();
        Long simId = simState.getId();
        List<HvacDtos.AnomalyResponse> recentAnomalies = anomalyRepository
                .findBySimulationIdOrderByDetectedAtDesc(simId, PageRequest.of(0, 15))
                .getContent().stream()
                .map(HvacAnomalyService::toDto)
                .toList();
        return buildAnalytics(simId, simState, period, recentAnomalies);
    }

    private HvacDtos.ManagerAnalyticsResponse buildAnalytics(
            Long simId,
            HvacDtos.SimulationStateResponse simState,
            String rawPeriod,
            List<HvacDtos.AnomalyResponse> recentAnomalies) {
        String period = normalizePeriod(rawPeriod);

        List<HvacSensorData> allSensors = new ArrayList<>(
                sensorDataRepository.findTop500BySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(simId));
        Collections.reverse(allSensors);

        LocalDateTime referenceNow = allSensors.isEmpty()
                ? LocalDateTime.now()
                : allSensors.get(allSensors.size() - 1).getRecordedAt();
        LocalDate today = referenceNow.toLocalDate();
        LocalDate weekAgo = today.minusDays(6);
        LocalDate monthAgo = today.minusDays(29);

        BigDecimal dailyEnergy = sumEnergy(allSensors, today, today);
        BigDecimal weeklyEnergy = sumEnergy(allSensors, weekAgo, today);
        BigDecimal monthlyEnergy = sumEnergy(allSensors, monthAgo, today);

        List<HvacAiRecommendation> allRecs = recommendationRepository
                .findBySimulationIdOrderByCreatedAtDesc(simId, PageRequest.of(0, 100))
                .getContent();
        long totalRecs = allRecs.size();
        long appliedRecs = allRecs.stream()
                .filter(r -> r.getStatus() == HvacRecommendationStatus.APPLIED)
                .count();
        long rejectedRecs = allRecs.stream()
                .filter(r -> r.getStatus() == HvacRecommendationStatus.REJECTED)
                .count();

        // AI optimization efficiency & estimated simulated savings derived from DB records
        BigDecimal efficiencyPct = totalRecs == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(appliedRecs * 100.0 / totalRecs).setScale(1, RoundingMode.HALF_UP);

        BigDecimal avgEnergy = allSensors.isEmpty()
                ? BigDecimal.ZERO
                : allSensors.stream()
                        .map(s -> s.getEnergyConsumption() != null ? s.getEnergyConsumption() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(allSensors.size()), 2, RoundingMode.HALF_UP);

        BigDecimal estimatedSaved = BigDecimal.ZERO;
        for (HvacAiRecommendation rec : allRecs) {
            if (rec.getStatus() == HvacRecommendationStatus.APPLIED && rec.getEstimatedEnergyConsumption() != null) {
                BigDecimal baseline = avgEnergy.max(rec.getEstimatedEnergyConsumption().multiply(new BigDecimal("1.08")));
                BigDecimal delta = baseline.subtract(rec.getEstimatedEnergyConsumption()).max(BigDecimal.ZERO);
                estimatedSaved = estimatedSaved.add(delta);
            }
        }
        if (estimatedSaved.compareTo(BigDecimal.ZERO) == 0 && appliedRecs > 0 && avgEnergy.compareTo(BigDecimal.ZERO) > 0) {
            estimatedSaved = avgEnergy.multiply(new BigDecimal("0.08"))
                    .multiply(BigDecimal.valueOf(appliedRecs))
                    .setScale(2, RoundingMode.HALF_UP);
        } else {
            estimatedSaved = estimatedSaved.setScale(2, RoundingMode.HALF_UP);
        }

        List<HvacDtos.EnergyPeriodPoint> series = buildEnergySeries(allSensors, period, appliedRecs > 0);
        String airQualityLabel = deriveAirQualityLabel(simState.getLatestSensor());

        return HvacDtos.ManagerAnalyticsResponse.builder()
                .period(period)
                .dailyEnergyKwh(dailyEnergy)
                .weeklyEnergyKwh(weeklyEnergy)
                .monthlyEnergyKwh(monthlyEnergy)
                .energySeries(series)
                .aiTotalRecommendations(totalRecs)
                .aiAppliedRecommendations(appliedRecs)
                .aiRejectedRecommendations(rejectedRecs)
                .aiOptimizationEfficiencyPct(efficiencyPct)
                .estimatedEnergySavedKwh(estimatedSaved)
                .energySavingsNote(SIMULATED_SAVINGS_NOTE)
                .airQualityLabel(airQualityLabel)
                .recentAnomalies(recentAnomalies)
                .build();
    }

    private BigDecimal sumEnergy(List<HvacSensorData> sensors, LocalDate fromDate, LocalDate toDate) {
        return sensors.stream()
                .filter(s -> s.getRecordedAt() != null)
                .filter(s -> {
                    LocalDate d = s.getRecordedAt().toLocalDate();
                    return !d.isBefore(fromDate) && !d.isAfter(toDate);
                })
                .map(s -> s.getEnergyConsumption() != null ? s.getEnergyConsumption() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private List<HvacDtos.EnergyPeriodPoint> buildEnergySeries(
            List<HvacSensorData> sensors, String period, boolean hasAppliedAi) {
        if (sensors.isEmpty()) {
            return List.of();
        }
        Map<String, List<HvacSensorData>> grouped = new LinkedHashMap<>();
        DateTimeFormatter hourFmt = DateTimeFormatter.ofPattern("HH:mm");
        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("dd/MM");
        WeekFields wf = WeekFields.ISO;

        for (HvacSensorData s : sensors) {
            if (s.getRecordedAt() == null) continue;
            String key = switch (period) {
                case "WEEK" -> s.getRecordedAt().toLocalDate().format(dayFmt);
                case "MONTH" -> {
                    int weekNum = s.getRecordedAt().get(wf.weekOfMonth());
                    yield "Tuần " + Math.max(1, weekNum) + " (" + s.getRecordedAt().getMonthValue() + ")";
                }
                default -> s.getRecordedAt().format(hourFmt);
            };
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(s);
        }

        List<HvacDtos.EnergyPeriodPoint> points = new ArrayList<>();
        BigDecimal savingsRatio = hasAppliedAi ? new BigDecimal("0.08") : BigDecimal.ZERO;
        for (Map.Entry<String, List<HvacSensorData>> entry : grouped.entrySet()) {
            BigDecimal sum = entry.getValue().stream()
                    .map(s -> s.getEnergyConsumption() != null ? s.getEnergyConsumption() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal saved = sum.multiply(savingsRatio).setScale(2, RoundingMode.HALF_UP);
            BigDecimal baseline = sum.add(saved).setScale(2, RoundingMode.HALF_UP);
            points.add(HvacDtos.EnergyPeriodPoint.builder()
                    .label(entry.getKey())
                    .energyKwh(sum)
                    .baselineEnergyKwh(baseline)
                    .estimatedSavedKwh(saved)
                    .sampleCount(entry.getValue().size())
                    .build());
        }
        int maxPoints = "DAY".equals(period) ? 18 : 12;
        if (points.size() > maxPoints) {
            return points.subList(points.size() - maxPoints, points.size());
        }
        return points;
    }

    private String deriveAirQualityLabel(HvacDtos.SensorDataResponse latest) {
        if (latest == null) return "Chưa có dữ liệu";
        int co2 = latest.getCo2() != null ? latest.getCo2() : 500;
        int aqi = latest.getAirQualityIndex() != null ? latest.getAirQualityIndex() : 50;
        if (co2 <= 800 && aqi <= 75) return "Tốt";
        if (co2 <= 1100 && aqi <= 120) return "Trung bình";
        return "Kém (Cần thông gió)";
    }

    private String normalizePeriod(String raw) {
        if (raw == null) return "DAY";
        String up = raw.trim().toUpperCase(Locale.ROOT);
        return switch (up) {
            case "WEEK", "MONTH" -> up;
            default -> "DAY";
        };
    }
}
