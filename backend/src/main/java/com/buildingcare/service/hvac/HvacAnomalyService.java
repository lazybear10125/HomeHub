package com.buildingcare.service.hvac;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HvacAnomalyService {

    private final HvacAnomalyRepository anomalyRepository;
    private final HvacEquipmentRepository equipmentRepository;
    private final HvacSimulationRepository simulationRepository;
    private final HvacSensorDataRepository sensorDataRepository;

    @Transactional(readOnly = true)
    public PageResponse<HvacDtos.AnomalyResponse> listAnomalies(Pageable pageable) {
        HvacSimulation sim = simulationRepository.findTopByOrderByIdAsc()
                .orElseThrow(() -> new ResourceNotFoundException("Chưa khởi tạo phiên mô phỏng HVAC"));
        Page<HvacAnomaly> page = anomalyRepository.findBySimulationIdOrderByDetectedAtDesc(sim.getId(), pageable);
        return PageResponse.from(page, HvacAnomalyService::toDto);
    }

    @Transactional(readOnly = true)
    public List<HvacDtos.AnomalyResponse> listOpenAnomalies(Long simulationId) {
        return anomalyRepository.findBySimulationIdAndStatusOrderByDetectedAtDesc(simulationId, HvacAnomalyStatus.OPEN)
                .stream()
                .map(HvacAnomalyService::toDto)
                .toList();
    }

    @Transactional
    public HvacDtos.AnomalyResponse updateStatus(Long id, HvacAnomalyStatus status) {
        HvacAnomaly anomaly = anomalyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cảnh báo bất thường"));
        anomaly.setStatus(status);
        if (status == HvacAnomalyStatus.RESOLVED) {
            anomaly.setResolvedAt(LocalDateTime.now());
        }
        anomaly = anomalyRepository.save(anomaly);
        return toDto(anomaly);
    }

    @Transactional
    public void evaluateAndRecord(HvacSimulation sim, HvacConfiguration cfg, HvacSensorData latest, HvacSensorData previous) {
        if (latest == null || cfg == null) {
            return;
        }

        // 1. High Temperature
        BigDecimal tempThreshold = cfg.getMaxTargetTemp().add(new BigDecimal("1.50"));
        if (latest.getTemperature().compareTo(tempThreshold) > 0) {
            createIfNotOpen(sim, null, "HIGH_TEMPERATURE", HvacAnomalySeverity.HIGH,
                    String.format("Nhiệt độ khu vực Shopping Area tăng cao (%s°C > ngưỡng %s°C) trong kịch bản mô phỏng.",
                            latest.getTemperature(), tempThreshold),
                    "Tăng công suất làm lạnh (COOLING), giảm nhiệt độ mục tiêu xuống 23–24°C và kiểm tra tải nhiệt.");
        }

        // 2. High Humidity
        if (latest.getHumidity().compareTo(cfg.getMaxHumidity()) > 0) {
            createIfNotOpen(sim, null, "HIGH_HUMIDITY", HvacAnomalySeverity.MEDIUM,
                    String.format("Độ ẩm mô phỏng vượt giới hạn (%s%% > %s%%).",
                            latest.getHumidity(), cfg.getMaxHumidity()),
                    "Duy trì chế độ COOLING kết hợp thông gió mức MEDIUM/HIGH để tách ẩm.");
        }

        // 3. High CO2
        if (latest.getCo2() > cfg.getMaxCo2()) {
            HvacAnomalySeverity sev = latest.getCo2() > cfg.getMaxCo2() + 300
                    ? HvacAnomalySeverity.CRITICAL : HvacAnomalySeverity.HIGH;
            createIfNotOpen(sim, null, "HIGH_CO2", sev,
                    String.format("Nồng độ CO2 mô phỏng đạt %d ppm (vượt ngưỡng %d ppm) do mật độ %d người.",
                            latest.getCo2(), cfg.getMaxCo2(), latest.getOccupancy()),
                    "Tăng mức thông gió (Ventilation) lên HIGH để cấp thêm gió tươi.");
        }

        // 4. Excessive Energy Consumption
        if (latest.getEnergyConsumption().compareTo(cfg.getMaxEnergyConsumption().multiply(new BigDecimal("0.90"))) > 0) {
            createIfNotOpen(sim, null, "EXCESSIVE_ENERGY", HvacAnomalySeverity.MEDIUM,
                    String.format("Mức tiêu thụ điện mô phỏng cao (%s kWh, ngưỡng tối đa %s kWh).",
                            latest.getEnergyConsumption(), cfg.getMaxEnergyConsumption()),
                    "Tối ưu nhiệt độ mục tiêu lên 24–25°C hoặc chuyển quạt về MEDIUM/AUTO khi mật độ giảm.");
        }

        // 5. Cooling Ineffective (HVAC running COOLING but temperature rose instead of cooling down)
        if (previous != null
                && latest.getOperatingMode() == HvacOperatingMode.COOLING
                && latest.getOperatingStatus() == HvacOperatingStatus.RUNNING
                && latest.getTemperature().compareTo(latest.getTargetTemperature().add(new BigDecimal("2.00"))) > 0
                && latest.getTemperature().compareTo(previous.getTemperature().add(new BigDecimal("0.20"))) > 0) {
            createIfNotOpen(sim, null, "INEFFECTIVE_COOLING", HvacAnomalySeverity.HIGH,
                    String.format("Hệ thống đang chạy COOLING nhưng nhiệt độ mô phỏng tiếp tục tăng (%s°C → %s°C).",
                            previous.getTemperature(), latest.getTemperature()),
                    "Kiểm tra trạng thái Chiller/AHU trong mô phỏng hoặc chuyển sang kịch bản kiểm tra bảo trì.");
        }

        // 6. Equipment Warning / Fault / Overdue Maintenance
        List<HvacEquipment> allEq = equipmentRepository.findAllByDeletedAtIsNullOrderByEquipmentCodeAsc();
        for (HvacEquipment eq : allEq) {
            if (eq.getOperatingStatus() == HvacOperatingStatus.FAULT || eq.getOperatingStatus() == HvacOperatingStatus.WARNING) {
                HvacAnomalySeverity sev = eq.getOperatingStatus() == HvacOperatingStatus.FAULT
                        ? HvacAnomalySeverity.CRITICAL : HvacAnomalySeverity.MEDIUM;
                String type = "EQUIPMENT_" + eq.getOperatingStatus().name();
                if (!anomalyRepository.existsByEquipmentIdAndAnomalyTypeAndStatus(eq.getId(), type, HvacAnomalyStatus.OPEN)) {
                    createIfNotOpen(sim, eq, type, sev,
                            String.format("Thiết bị mô phỏng %s (%s) đang ở trạng thái %s tại %s.",
                                    eq.getEquipmentCode(), eq.getName(), eq.getOperatingStatus(), eq.getZone()),
                            "Lập kế hoạch kiểm tra bảo trì cho thiết bị mô phỏng và chuyển tải dự phòng nếu cần.");
                }
            }
            if ("OVERDUE".equals(eq.getMaintenanceStatus())
                    && !anomalyRepository.existsByEquipmentIdAndAnomalyTypeAndStatus(eq.getId(), "MAINTENANCE_OVERDUE", HvacAnomalyStatus.OPEN)) {
                createIfNotOpen(sim, eq, "MAINTENANCE_OVERDUE", HvacAnomalySeverity.MEDIUM,
                        String.format("Thiết bị %s (%s) có lịch bảo trì mô phỏng đã quá hạn.",
                                eq.getEquipmentCode(), eq.getName()),
                        "Phân công kỹ thuật viên hoàn tất bảo trì định kỳ.");
            }
        }
    }

    private void createIfNotOpen(
            HvacSimulation sim,
            HvacEquipment eq,
            String anomalyType,
            HvacAnomalySeverity severity,
            String description,
            String recommendation) {
        if (eq == null && anomalyRepository.existsBySimulationIdAndAnomalyTypeAndStatus(
                sim.getId(), anomalyType, HvacAnomalyStatus.OPEN)) {
            return;
        }
        anomalyRepository.save(HvacAnomaly.builder()
                .simulation(sim)
                .equipment(eq)
                .anomalyType(anomalyType)
                .severity(severity)
                .description(description)
                .recommendation(recommendation)
                .status(HvacAnomalyStatus.OPEN)
                .detectedAt(LocalDateTime.now())
                .build());
    }

    public static HvacDtos.AnomalyResponse toDto(HvacAnomaly a) {
        return HvacDtos.AnomalyResponse.builder()
                .id(a.getId())
                .equipmentId(a.getEquipment() != null ? a.getEquipment().getId() : null)
                .equipmentCode(a.getEquipment() != null ? a.getEquipment().getEquipmentCode() : null)
                .equipmentName(a.getEquipment() != null ? a.getEquipment().getName() : null)
                .anomalyType(a.getAnomalyType())
                .severity(a.getSeverity())
                .description(a.getDescription())
                .recommendation(a.getRecommendation())
                .status(a.getStatus())
                .detectedAt(a.getDetectedAt())
                .resolvedAt(a.getResolvedAt())
                .build();
    }
}
