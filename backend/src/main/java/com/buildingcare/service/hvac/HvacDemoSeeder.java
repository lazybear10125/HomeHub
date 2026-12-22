package com.buildingcare.service.hvac;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Idempotent simulated dataset initializer for the HomeHub AI Smart HVAC module
 * (Commercial Center Floor 3: Shopping Area & Mechanical Room).
 */
@Slf4j
@Component
@Order(30)
@RequiredArgsConstructor
public class HvacDemoSeeder implements ApplicationRunner {

    private final HvacEquipmentRepository equipmentRepository;
    private final HvacSimulationService simulationService;
    private final HvacOperatingScheduleRepository scheduleRepository;
    private final HvacMaintenancePlanRepository maintenancePlanRepository;
    private final HvacMaintenanceHistoryRepository maintenanceHistoryRepository;
    private final HvacSensorDataRepository sensorDataRepository;
    private final HvacAiRecommendationRepository recommendationRepository;
    private final HvacOperationHistoryRepository operationHistoryRepository;
    private final HvacAnomalyRepository anomalyRepository;
    private final UserRepository userRepository;

    @Override
    public void run(ApplicationArguments args) {
        User tech1 = userRepository.findByUsernameWithRoles("tech1").orElse(null);
        User tech2 = userRepository.findByUsernameWithRoles("tech2").orElse(tech1);

        List<HvacEquipment> savedDevices;
        if (equipmentRepository.countByDeletedAtIsNull() == 0) {
            log.info("Initializing simulated HomeHub AI Smart HVAC dataset (Commercial Center Floor 3)...");
            savedDevices = seedEquipment(tech1, tech2);
        } else {
            savedDevices = equipmentRepository.findAll().stream()
                    .filter(e -> e.getDeletedAt() == null)
                    .toList();
        }

        HvacSimulation sim = simulationService.getOrCreateSimulation();
        simulationService.getOrCreateConfiguration(sim);
        simulationService.getCurrentState();

        seedTimeSeriesSensorsIfSparse(sim);
        seedSchedulesIfEmpty(sim);
        seedMaintenanceIfMinimal(savedDevices, tech1, tech2);
        seedAiAndAnomaliesIfEmpty(sim, savedDevices);
    }

    private List<HvacEquipment> seedEquipment(User tech1, User tech2) {

        List<HvacEquipment> devices = List.of(
                HvacEquipment.builder()
                        .equipmentCode("CHILLER-01")
                        .name("Chiller Trung tâm #1")
                        .equipmentType(HvacEquipmentType.CHILLER)
                        .manufacturer("Trane")
                        .model("RTHD-250")
                        .serialNumber("TRN-2024-CH01")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Mechanical Room")
                        .floor(3)
                        .zone("Mechanical Room")
                        .ratedCapacity("250 RT")
                        .installationDate(LocalDate.of(2024, 3, 15))
                        .warrantyExpiryDate(LocalDate.of(2029, 3, 15))
                        .operatingStatus(HvacOperatingStatus.RUNNING)
                        .assignedTechnician(tech1)
                        .description("Máy làm lạnh nước trung tâm phục vụ khu thương mại tầng 3")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("AHU-03-01")
                        .name("AHU Khu mua sắm chính Tầng 3")
                        .equipmentType(HvacEquipmentType.AHU)
                        .manufacturer("Carrier")
                        .model("39HQ-18")
                        .serialNumber("CAR-2024-AHU03")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Mechanical Room")
                        .floor(3)
                        .zone("Mechanical Room")
                        .ratedCapacity("18,000 CFM")
                        .installationDate(LocalDate.of(2024, 3, 20))
                        .warrantyExpiryDate(LocalDate.of(2028, 3, 20))
                        .operatingStatus(HvacOperatingStatus.RUNNING)
                        .assignedTechnician(tech1)
                        .description("Bộ xử lý không khí cấp gió lạnh & gió tươi cho Shopping Area tầng 3")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("FCU-03-01")
                        .name("FCU Sảnh Shopping Area Bắc")
                        .equipmentType(HvacEquipmentType.FCU)
                        .manufacturer("Daikin")
                        .model("FWF-06")
                        .serialNumber("DAI-2024-FCU31")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Shopping Area")
                        .floor(3)
                        .zone("Shopping Area")
                        .ratedCapacity("6.5 kW")
                        .installationDate(LocalDate.of(2024, 4, 1))
                        .warrantyExpiryDate(LocalDate.of(2027, 4, 1))
                        .operatingStatus(HvacOperatingStatus.RUNNING)
                        .assignedTechnician(tech1)
                        .description("Dàn trao đổi nhiệt cục bộ khu gian hàng phía Bắc tầng 3")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("CT-01")
                        .name("Tháp giải nhiệt Cooling Tower #1")
                        .equipmentType(HvacEquipmentType.COOLING_TOWER)
                        .manufacturer("Liang Chi")
                        .model("LBC-300")
                        .serialNumber("LC-2024-CT01")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Mechanical Room")
                        .floor(3)
                        .zone("Mechanical Room")
                        .ratedCapacity("300 RT")
                        .installationDate(LocalDate.of(2024, 3, 10))
                        .warrantyExpiryDate(LocalDate.of(2029, 3, 10))
                        .operatingStatus(HvacOperatingStatus.RUNNING)
                        .assignedTechnician(tech1)
                        .description("Tháp giải nhiệt tuần hoàn nước giải nhiệt bình ngưng Chiller")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("CHWP-01")
                        .name("Bơm nước lạnh Chilled Water Pump #1")
                        .equipmentType(HvacEquipmentType.CHILLED_WATER_PUMP)
                        .manufacturer("Grundfos")
                        .model("NK-100-200")
                        .serialNumber("GF-2024-P01")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Mechanical Room")
                        .floor(3)
                        .zone("Mechanical Room")
                        .ratedCapacity("22 kW · 140 m³/h")
                        .installationDate(LocalDate.of(2024, 3, 12))
                        .warrantyExpiryDate(LocalDate.of(2028, 3, 12))
                        .operatingStatus(HvacOperatingStatus.RUNNING)
                        .assignedTechnician(tech1)
                        .description("Bơm tuần hoàn nước lạnh từ Chiller tới AHU và FCU tầng 3")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("SENSOR-03-01")
                        .name("Cảm biến môi trường Shopping Area #1")
                        .equipmentType(HvacEquipmentType.SENSOR)
                        .manufacturer("Siemens")
                        .model("QPA2062")
                        .serialNumber("SIE-2024-S301")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Shopping Area")
                        .floor(3)
                        .zone("Shopping Area")
                        .ratedCapacity("Temp / RH / CO2")
                        .installationDate(LocalDate.of(2024, 4, 5))
                        .warrantyExpiryDate(LocalDate.of(2027, 4, 5))
                        .operatingStatus(HvacOperatingStatus.RUNNING)
                        .assignedTechnician(tech1)
                        .description("Cảm biến mô phỏng nhiệt độ, độ ẩm và CO2 trung tâm khu mua sắm tầng 3")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("CHILLER-02")
                        .name("Chiller Dự phòng #2")
                        .equipmentType(HvacEquipmentType.CHILLER)
                        .manufacturer("Trane")
                        .model("RTHD-250")
                        .serialNumber("TRN-2024-CH02")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Mechanical Room")
                        .floor(3)
                        .zone("Mechanical Room")
                        .ratedCapacity("250 RT")
                        .installationDate(LocalDate.of(2024, 3, 15))
                        .warrantyExpiryDate(LocalDate.of(2029, 3, 15))
                        .operatingStatus(HvacOperatingStatus.STOPPED)
                        .assignedTechnician(tech2)
                        .description("Chiller dự phòng luân phiên chạy giờ cao điểm tầng 3")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("AHU-03-02")
                        .name("AHU Khu giải trí & Ẩm thực Tầng 3")
                        .equipmentType(HvacEquipmentType.AHU)
                        .manufacturer("Carrier")
                        .model("39HQ-15")
                        .serialNumber("CAR-2024-AHU32")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Mechanical Room")
                        .floor(3)
                        .zone("Mechanical Room")
                        .ratedCapacity("15,000 CFM")
                        .installationDate(LocalDate.of(2024, 3, 22))
                        .warrantyExpiryDate(LocalDate.of(2028, 3, 22))
                        .operatingStatus(HvacOperatingStatus.WARNING)
                        .assignedTechnician(tech1)
                        .description("Bộ xử lý không khí cấp gió khu giải trí tầng 3 (cảnh báo chênh áp lọc gió)")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("FCU-03-02")
                        .name("FCU Sảnh Shopping Area Nam")
                        .equipmentType(HvacEquipmentType.FCU)
                        .manufacturer("Daikin")
                        .model("FWF-06")
                        .serialNumber("DAI-2024-FCU32")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Shopping Area")
                        .floor(3)
                        .zone("Shopping Area")
                        .ratedCapacity("6.5 kW")
                        .installationDate(LocalDate.of(2024, 4, 2))
                        .warrantyExpiryDate(LocalDate.of(2027, 4, 2))
                        .operatingStatus(HvacOperatingStatus.MAINTENANCE)
                        .assignedTechnician(tech2)
                        .description("Dàn lạnh cục bộ khu gian hàng phía Nam đang bảo trì định kỳ")
                        .build(),
                HvacEquipment.builder()
                        .equipmentCode("SENSOR-03-02")
                        .name("Cảm biến môi trường Khu giải trí #2")
                        .equipmentType(HvacEquipmentType.SENSOR)
                        .manufacturer("Siemens")
                        .model("QPA2062")
                        .serialNumber("SIE-2024-S302")
                        .buildingName("Trung tâm thương mại")
                        .location("Tầng 3 — Shopping Area")
                        .floor(3)
                        .zone("Shopping Area")
                        .ratedCapacity("Temp / RH / CO2")
                        .installationDate(LocalDate.of(2024, 4, 5))
                        .warrantyExpiryDate(LocalDate.of(2027, 4, 5))
                        .operatingStatus(HvacOperatingStatus.RUNNING)
                        .assignedTechnician(tech1)
                        .description("Cảm biến mô phỏng chất lượng không khí khu giải trí tầng 3")
                        .build()
        );
        return equipmentRepository.saveAll(devices);
    }

    private void seedTimeSeriesSensorsIfSparse(HvacSimulation sim) {
        if (sensorDataRepository.findTop500BySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId()).size() >= 15) {
            return;
        }
        LocalDateTime base = LocalDateTime.now().minusHours(72);
        List<HvacSensorData> points = new java.util.ArrayList<>();
        for (int i = 0; i < 24; i++) {
            LocalDateTime ts = base.plusHours(i * 3L);
            int hour = ts.getHour();
            boolean peak = hour >= 10 && hour <= 21;
            int occupancy = peak ? 140 + (i % 5) * 28 : 25 + (i % 3) * 12;
            BigDecimal temp = BigDecimal.valueOf(peak ? 24.4 + (i % 4) * 0.55 : 23.2 + (i % 3) * 0.3);
            BigDecimal hum = BigDecimal.valueOf(peak ? 57.0 + (i % 4) * 2.1 : 53.5 + (i % 3) * 1.4);
            int co2 = peak ? 660 + (i % 5) * 55 : 470 + (i % 3) * 25;
            BigDecimal energy = BigDecimal.valueOf(peak ? 96.0 + (i % 4) * 9.5 : 48.0 + (i % 3) * 6.0);
            points.add(HvacSensorData.builder()
                    .simulation(sim)
                    .temperature(temp)
                    .humidity(hum)
                    .co2(co2)
                    .occupancy(occupancy)
                    .outdoorTemperature(BigDecimal.valueOf(peak ? 33.0 + (i % 3) * 0.8 : 27.5))
                    .outdoorHumidity(BigDecimal.valueOf(peak ? 68.0 : 74.0))
                    .airQualityIndex(co2 > 820 ? 78 : 48)
                    .energyConsumption(energy)
                    .coolingLoad(energy.multiply(new BigDecimal("0.92")))
                    .targetTemperature(new BigDecimal("24.00"))
                    .operatingMode(HvacOperatingMode.COOLING)
                    .operatingStatus(HvacOperatingStatus.RUNNING)
                    .recordedAt(ts)
                    .build());
        }
        sensorDataRepository.saveAll(points);
        for (int i = 0; i < 3; i++) {
            simulationService.stepSimulationTick();
        }
    }

    private void seedSchedulesIfEmpty(HvacSimulation sim) {

        if (scheduleRepository.findBySimulationIdOrderByStartTimeAscIdAsc(sim.getId()).isEmpty()) {
            scheduleRepository.saveAll(List.of(
                    HvacOperatingSchedule.builder()
                            .simulation(sim)
                            .scheduleName("Làm lạnh trước giờ mở cửa")
                            .dayOfWeek("ALL")
                            .startTime(LocalTime.of(7, 30))
                            .endTime(LocalTime.of(8, 0))
                            .operatingMode(HvacOperatingMode.COOLING)
                            .targetTemperature(new BigDecimal("24.00"))
                            .enabled(true)
                            .build(),
                    HvacOperatingSchedule.builder()
                            .simulation(sim)
                            .scheduleName("Vận hành giờ mở cửa buổi sáng")
                            .dayOfWeek("ALL")
                            .startTime(LocalTime.of(8, 0))
                            .endTime(LocalTime.of(12, 0))
                            .operatingMode(HvacOperatingMode.COOLING)
                            .targetTemperature(new BigDecimal("24.00"))
                            .enabled(true)
                            .build(),
                    HvacOperatingSchedule.builder()
                            .simulation(sim)
                            .scheduleName("Cao điểm trưa (Occupancy cao)")
                            .dayOfWeek("ALL")
                            .startTime(LocalTime.of(12, 0))
                            .endTime(LocalTime.of(15, 0))
                            .operatingMode(HvacOperatingMode.COOLING)
                            .targetTemperature(new BigDecimal("23.00"))
                            .enabled(true)
                            .build(),
                    HvacOperatingSchedule.builder()
                            .simulation(sim)
                            .scheduleName("Giảm tải buổi chiều - tối")
                            .dayOfWeek("ALL")
                            .startTime(LocalTime.of(15, 0))
                            .endTime(LocalTime.of(22, 0))
                            .operatingMode(HvacOperatingMode.AUTO)
                            .targetTemperature(new BigDecimal("24.50"))
                            .enabled(true)
                            .build()
            ));
        }
    }

    private void seedMaintenanceIfMinimal(List<HvacEquipment> savedDevices, User tech1, User tech2) {
        if (maintenancePlanRepository.count() <= 1 && savedDevices.size() >= 3) {
            HvacEquipment eq0 = savedDevices.get(0);
            HvacEquipment eq1 = savedDevices.get(1);
            HvacEquipment eq2 = savedDevices.get(2);

            HvacMaintenancePlan completedPlan = maintenancePlanRepository.save(HvacMaintenancePlan.builder()
                    .equipment(eq0)
                    .assignedTechnician(tech1)
                    .maintenanceType(HvacMaintenanceType.PREVENTIVE)
                    .scheduledDate(LocalDate.now().minusDays(7))
                    .status(HvacMaintenanceStatus.COMPLETED)
                    .priority(HvacMaintenancePriority.HIGH)
                    .description("Kiểm tra áp suất gas lạnh & vệ sinh dàn ngưng Chiller (mô phỏng)")
                    .build());

            if (maintenancePlanRepository.count() <= 2) {
                maintenancePlanRepository.saveAll(List.of(
                        HvacMaintenancePlan.builder()
                                .equipment(eq1)
                                .assignedTechnician(tech1)
                                .maintenanceType(HvacMaintenanceType.PREVENTIVE)
                                .scheduledDate(LocalDate.now().plusDays(2))
                                .status(HvacMaintenanceStatus.PLANNED)
                                .priority(HvacMaintenancePriority.MEDIUM)
                                .description("Vệ sinh lọc gió AHU-03-01 và kiểm tra dây đai quạt (dữ liệu mô phỏng)")
                                .build(),
                        HvacMaintenancePlan.builder()
                                .equipment(eq2)
                                .assignedTechnician(tech2)
                                .maintenanceType(HvacMaintenanceType.INSPECTION)
                                .scheduledDate(LocalDate.now())
                                .status(HvacMaintenanceStatus.IN_PROGRESS)
                                .priority(HvacMaintenancePriority.HIGH)
                                .description("Kiểm tra van nước lạnh & cảm biến nhiệt FCU-03-01 (mô phỏng)")
                                .build()
                ));
            }

            if (maintenanceHistoryRepository.count() == 0) {
                maintenanceHistoryRepository.saveAll(List.of(
                        HvacMaintenanceHistory.builder()
                                .equipment(eq0)
                                .technician(tech1)
                                .plan(completedPlan)
                                .maintenanceDate(LocalDateTime.now().minusDays(7))
                                .description("Hoàn tất vệ sinh dàn ngưng & hiệu chỉnh cảm biến áp suất")
                                .result("COMPLETED")
                                .cost(new BigDecimal("1250000"))
                                .duration(90)
                                .notes("Chi phí mô phỏng, hệ thống vận hành ổn định sau bảo trì")
                                .build(),
                        HvacMaintenanceHistory.builder()
                                .equipment(eq1)
                                .technician(tech1)
                                .maintenanceDate(LocalDateTime.now().minusDays(18))
                                .description("Thay lọc sơ cấp AHU tầng 3 khu thương mại")
                                .result("COMPLETED")
                                .cost(new BigDecimal("850000"))
                                .duration(45)
                                .notes("Chi phí mô phỏng định kỳ")
                                .build()
                ));
            }
        }
    }

    private void seedAiAndAnomaliesIfEmpty(HvacSimulation sim, List<HvacEquipment> savedDevices) {
        if (recommendationRepository.count() == 0) {
            recommendationRepository.saveAll(List.of(
                    HvacAiRecommendation.builder()
                            .simulation(sim)
                            .recommendationType("OPTIMIZE_ENERGY_COMFORT")
                            .recommendedMode(HvacOperatingMode.COOLING)
                            .targetTemperature(new BigDecimal("24.00"))
                            .fanLevel(HvacLevel.MEDIUM)
                            .ventilationLevel(HvacLevel.HIGH)
                            .estimatedEnergyConsumption(new BigDecimal("98.50"))
                            .explanation("Mật độ khách tầng 3 tăng cao khung giờ trưa, tăng thông gió HIGH để giữ CO2 < 750 ppm.")
                            .optimizationObjective("BALANCE_COMFORT_AND_ENERGY")
                            .confidence(new BigDecimal("0.91"))
                            .status(HvacRecommendationStatus.APPLIED)
                            .appliedAt(LocalDateTime.now().minusHours(6))
                            .build(),
                    HvacAiRecommendation.builder()
                            .simulation(sim)
                            .recommendationType("PEAK_LOAD_SHAVING")
                            .recommendedMode(HvacOperatingMode.AUTO)
                            .targetTemperature(new BigDecimal("24.50"))
                            .fanLevel(HvacLevel.MEDIUM)
                            .ventilationLevel(HvacLevel.MEDIUM)
                            .estimatedEnergyConsumption(new BigDecimal("89.20"))
                            .explanation("Đề xuất nâng nhiệt độ mục tiêu lên 24.5°C để tiết kiệm ~9% điện năng mô phỏng.")
                            .optimizationObjective("MINIMIZE_ENERGY")
                            .confidence(new BigDecimal("0.87"))
                            .status(HvacRecommendationStatus.PENDING)
                            .build(),
                    HvacAiRecommendation.builder()
                            .simulation(sim)
                            .recommendationType("SAFETY_REJECTED_SAMPLE")
                            .recommendedMode(HvacOperatingMode.COOLING)
                            .targetTemperature(new BigDecimal("17.00"))
                            .fanLevel(HvacLevel.HIGH)
                            .ventilationLevel(HvacLevel.HIGH)
                            .estimatedEnergyConsumption(new BigDecimal("145.00"))
                            .explanation("[Từ chối bởi Safety Rules] Nhiệt độ 17.00°C nằm ngoài giới hạn an toàn (20.00°C – 28.00°C).")
                            .optimizationObjective("MAXIMIZE_COOLING")
                            .confidence(new BigDecimal("0.42"))
                            .status(HvacRecommendationStatus.REJECTED)
                            .build()
            ));
        }

        if (operationHistoryRepository.count() == 0) {
            operationHistoryRepository.saveAll(List.of(
                    HvacOperationHistory.builder()
                            .simulation(sim)
                            .decisionSource("AI_AUTOMATIC")
                            .configurationSnapshot("{\"mode\":\"COOLING\",\"targetTemp\":24.0,\"fan\":\"MEDIUM\",\"ventilation\":\"HIGH\"}")
                            .explanation("AI tự động tăng mức thông gió lên HIGH khi mật độ khách đạt 185 người tại Shopping Area Tầng 3.")
                            .actorUsername("ai-engine")
                            .build(),
                    HvacOperationHistory.builder()
                            .simulation(sim)
                            .decisionSource("MANUAL")
                            .configurationSnapshot("{\"mode\":\"COOLING\",\"targetTemp\":24.0,\"fan\":\"MEDIUM\",\"ventilation\":\"MEDIUM\"}")
                            .explanation("Ban quản lý thiết lập cấu hình chuẩn cho Tầng 3 – Khu thương mại và giải trí.")
                            .actorUsername("manager")
                            .build()
            ));
        }

        if (anomalyRepository.count() == 0 && savedDevices.size() >= 2) {
            anomalyRepository.saveAll(List.of(
                    HvacAnomaly.builder()
                            .simulation(sim)
                            .equipment(savedDevices.get(1))
                            .anomalyType("HIGH_CO2_PEAK")
                            .severity(HvacAnomalySeverity.MEDIUM)
                            .description("Nồng độ CO2 khu Shopping Area Tầng 3 tăng nhẹ lên 940 ppm trong khung giờ cao điểm (dữ liệu mô phỏng).")
                            .recommendation("Tăng mức thông gió (Ventilation) lên HIGH và kiểm tra cửa gió tươi AHU-03-01.")
                            .status(HvacAnomalyStatus.OPEN)
                            .detectedAt(LocalDateTime.now().minusHours(2))
                            .build(),
                    HvacAnomaly.builder()
                            .simulation(sim)
                            .equipment(savedDevices.get(0))
                            .anomalyType("ENERGY_SPIKE_WARNING")
                            .severity(HvacAnomalySeverity.HIGH)
                            .description("Công suất tiêu thụ mô phỏng của Chiller-01 vượt ngưỡng trung bình 18% trong 20 phút.")
                            .recommendation("Kiểm tra nhiệt độ nước giải nhiệt từ Cooling Tower CT-01 và tối ưu điểm đặt 24.5°C.")
                            .status(HvacAnomalyStatus.ACKNOWLEDGED)
                            .detectedAt(LocalDateTime.now().minusHours(8))
                            .build(),
                    HvacAnomaly.builder()
                            .simulation(sim)
                            .equipment(savedDevices.get(2))
                            .anomalyType("FILTER_PRESSURE_DROP")
                            .severity(HvacAnomalySeverity.LOW)
                            .description("Chênh áp lọc gió FCU-03-01 tăng nhẹ (mô phỏng), cần vệ sinh định kỳ.")
                            .recommendation("Đã lên lịch vệ sinh lọc gió và hoàn tất kiểm tra.")
                            .status(HvacAnomalyStatus.RESOLVED)
                            .detectedAt(LocalDateTime.now().minusDays(2))
                            .resolvedAt(LocalDateTime.now().minusDays(1))
                            .build()
            ));
        }
    }
}
