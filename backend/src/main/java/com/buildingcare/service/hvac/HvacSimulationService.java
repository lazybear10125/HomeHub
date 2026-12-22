package com.buildingcare.service.hvac;

import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class HvacSimulationService {

    private final HvacSimulationRepository simulationRepository;
    private final HvacConfigurationRepository configurationRepository;
    private final HvacSensorDataRepository sensorDataRepository;
    private final HvacEquipmentRepository equipmentRepository;
    private final HvacOperationHistoryRepository operationHistoryRepository;
    private final HvacAiRecommendationRepository recommendationRepository;
    private final HvacSafetyRulesService safetyRulesService;
    private final HvacScheduleService scheduleService;
    private final HvacAnomalyService anomalyService;
    private final ObjectMapper objectMapper;

    @Transactional
    public HvacDtos.SimulationStateResponse getCurrentState() {
        HvacSimulation sim = getOrCreateSimulation();
        HvacConfiguration cfg = getOrCreateConfiguration(sim);
        HvacSensorData latest = sensorDataRepository
                .findTopBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId())
                .orElseGet(() -> createBaselineSensorData(sim, cfg));
        HvacAiRecommendation latestRec = recommendationRepository
                .findTopBySimulationIdOrderByCreatedAtDesc(sim.getId())
                .orElse(null);

        return HvacDtos.SimulationStateResponse.builder()
                .id(sim.getId())
                .scenario(sim.getScenario())
                .simulationStatus(sim.getSimulationStatus())
                .simulationSpeed(sim.getSimulationSpeed())
                .currentTime(sim.getCurrentTime())
                .tickCount(sim.getTickCount())
                .aiDegraded(sim.isAiDegraded())
                .aiStatusMessage(sim.getAiStatusMessage())
                .configuration(toConfigDto(cfg))
                .latestSensor(toSensorDto(latest))
                .latestRecommendation(latestRec != null ? HvacAiService.toRecommendationDto(latestRec) : null)
                .build();
    }

    @Transactional(readOnly = true)
    public List<HvacDtos.SensorDataResponse> getSensorHistory(int limit, LocalDateTime from, LocalDateTime to) {
        HvacSimulation sim = getOrCreateSimulation();
        if (from != null && to != null) {
            return sensorDataRepository
                    .findBySimulationIdAndEquipmentIsNullAndRecordedAtBetweenOrderByRecordedAtAsc(sim.getId(), from, to)
                    .stream()
                    .map(HvacSimulationService::toSensorDto)
                    .toList();
        }
        int safeLimit = Math.min(Math.max(1, limit), 120);
        List<HvacSensorData> desc = sensorDataRepository
                .findBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId(), PageRequest.of(0, safeLimit));
        List<HvacSensorData> asc = new ArrayList<>(desc);
        Collections.reverse(asc);
        return asc.stream().map(HvacSimulationService::toSensorDto).toList();
    }

    @Transactional
    public HvacDtos.SimulationStateResponse startSimulation() {
        HvacSimulation sim = getOrCreateSimulation();
        sim.setSimulationStatus(HvacSimulationStatus.RUNNING);
        simulationRepository.save(sim);
        recordOperation(sim, getOrCreateConfiguration(sim), "SIMULATION_START", "Bắt đầu chạy mô phỏng HVAC");
        return getCurrentState();
    }

    @Transactional
    public HvacDtos.SimulationStateResponse stopSimulation() {
        HvacSimulation sim = getOrCreateSimulation();
        sim.setSimulationStatus(HvacSimulationStatus.STOPPED);
        simulationRepository.save(sim);
        recordOperation(sim, getOrCreateConfiguration(sim), "SIMULATION_STOP", "Tạm dừng mô phỏng HVAC");
        return getCurrentState();
    }

    @Transactional
    public HvacDtos.SimulationStateResponse resetSimulation() {
        HvacSimulation sim = getOrCreateSimulation();
        HvacConfiguration cfg = getOrCreateConfiguration(sim);
        sim.setScenario(HvacScenario.NORMAL_OPERATION);
        sim.setSimulationStatus(HvacSimulationStatus.STOPPED);
        sim.setSimulationSpeed(1);
        sim.setTickCount(0L);
        sim.setCurrentTime(LocalDateTime.now());
        sim.setAiDegraded(false);
        sim.setAiStatusMessage(null);
        simulationRepository.save(sim);

        cfg.setOperatingMode(HvacOperatingMode.COOLING);
        cfg.setTargetTemperature(new BigDecimal("24.00"));
        cfg.setFanLevel(HvacLevel.MEDIUM);
        cfg.setVentilationLevel(HvacLevel.MEDIUM);
        configurationRepository.save(cfg);

        createBaselineSensorData(sim, cfg);
        recordOperation(sim, cfg, "SIMULATION_RESET", "Đặt lại dữ liệu mô phỏng về trạng thái chuẩn");
        return getCurrentState();
    }

    @Transactional
    public HvacDtos.SimulationStateResponse updateSpeed(int speed) {
        if (speed < 1 || speed > 10) {
            throw new BusinessException("Tốc độ mô phỏng phải từ 1x đến 10x");
        }
        HvacSimulation sim = getOrCreateSimulation();
        sim.setSimulationSpeed(speed);
        simulationRepository.save(sim);
        return getCurrentState();
    }

    @Transactional
    public HvacDtos.SimulationStateResponse updateScenario(HvacScenario scenario) {
        HvacSimulation sim = getOrCreateSimulation();
        sim.setScenario(scenario);
        simulationRepository.save(sim);
        recordOperation(sim, getOrCreateConfiguration(sim), "SCENARIO_CHANGE",
                "Chuyển kịch bản mô phỏng sang " + scenario.name());
        return getCurrentState();
    }

    @Transactional
    public HvacDtos.ConfigurationResponse updateConfiguration(HvacDtos.ConfigurationUpdateRequest req) {
        HvacSimulation sim = getOrCreateSimulation();
        HvacConfiguration cfg = getOrCreateConfiguration(sim);

        if (req.getMinTargetTemp() != null || req.getMaxTargetTemp() != null) {
            BigDecimal nextMin = req.getMinTargetTemp() != null ? req.getMinTargetTemp() : cfg.getMinTargetTemp();
            BigDecimal nextMax = req.getMaxTargetTemp() != null ? req.getMaxTargetTemp() : cfg.getMaxTargetTemp();
            if (!safetyRulesService.isValidSafetyBounds(nextMin, nextMax,
                    req.getAllowedStartHour() != null ? req.getAllowedStartHour() : cfg.getAllowedStartHour(),
                    req.getAllowedEndHour() != null ? req.getAllowedEndHour() : cfg.getAllowedEndHour())) {
                throw new BusinessException("Giới hạn nhiệt độ hoặc khung giờ an toàn không hợp lệ");
            }
            cfg.setMinTargetTemp(nextMin);
            cfg.setMaxTargetTemp(nextMax);
        }
        if (req.getMaxHumidity() != null) cfg.setMaxHumidity(req.getMaxHumidity());
        if (req.getMaxCo2() != null) cfg.setMaxCo2(req.getMaxCo2());
        if (req.getMaxFanLevel() != null) cfg.setMaxFanLevel(req.getMaxFanLevel());
        if (req.getAllowedOperatingModes() != null && !req.getAllowedOperatingModes().isBlank()) {
            cfg.setAllowedOperatingModes(req.getAllowedOperatingModes().trim().toUpperCase(Locale.ROOT));
        }
        if (req.getAllowedStartHour() != null && !req.getAllowedStartHour().isBlank()) {
            cfg.setAllowedStartHour(req.getAllowedStartHour().trim());
        }
        if (req.getAllowedEndHour() != null && !req.getAllowedEndHour().isBlank()) {
            cfg.setAllowedEndHour(req.getAllowedEndHour().trim());
        }
        if (req.getMaxEnergyConsumption() != null) cfg.setMaxEnergyConsumption(req.getMaxEnergyConsumption());
        if (req.getAiDecisionIntervalSeconds() != null) cfg.setAiDecisionIntervalSeconds(req.getAiDecisionIntervalSeconds());
        if (req.getSensorRetentionHours() != null) cfg.setSensorRetentionHours(req.getSensorRetentionHours());

        var safety = safetyRulesService.validateDecision(
                req.getOperatingMode(),
                req.getTargetTemperature(),
                req.getFanLevel(),
                req.getVentilationLevel(),
                null,
                null,
                cfg);
        if (!safety.valid()) {
            throw new BusinessException(safety.reason());
        }

        cfg.setOperatingMode(req.getOperatingMode());
        cfg.setTargetTemperature(req.getTargetTemperature());
        cfg.setFanLevel(req.getFanLevel());
        cfg.setVentilationLevel(req.getVentilationLevel());
        if (req.getOperatingSchedule() != null) {
            cfg.setOperatingSchedule(req.getOperatingSchedule().trim());
        }
        if (req.getControlMode() != null) {
            cfg.setControlMode(req.getControlMode());
        }
        cfg = configurationRepository.save(cfg);
        recordOperation(sim, cfg, "MANUAL",
                String.format("Cập nhật cấu hình HVAC: %s, %s°C, Quạt %s, Thông gió %s",
                        cfg.getOperatingMode(), cfg.getTargetTemperature(), cfg.getFanLevel(), cfg.getVentilationLevel()));
        return toConfigDto(cfg);
    }

    @Transactional
    public HvacDtos.ConfigurationResponse updateControlMode(HvacControlMode mode) {
        HvacSimulation sim = getOrCreateSimulation();
        HvacConfiguration cfg = getOrCreateConfiguration(sim);
        cfg.setControlMode(mode);
        cfg = configurationRepository.save(cfg);
        recordOperation(sim, cfg, "CONTROL_MODE", "Chuyển chế độ điều khiển sang " + mode.name());
        return toConfigDto(cfg);
    }

    /**
     * Advances simulation by 1 physics step (continuous thermal, humidity, CO2 & energy balance).
     */
    @Transactional
    public HvacSensorData stepSimulationTick() {
        HvacSimulation sim = getOrCreateSimulation();
        HvacConfiguration cfg = getOrCreateConfiguration(sim);
        HvacSensorData prev = sensorDataRepository
                .findTopBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId())
                .orElseGet(() -> createBaselineSensorData(sim, cfg));

        long nextTick = sim.getTickCount() + 1;
        int minutesAdvance = Math.max(1, sim.getSimulationSpeed()) * 5;
        LocalDateTime nextSimTime = sim.getCurrentTime().plusMinutes(minutesAdvance);
        sim.setTickCount(nextTick);
        sim.setCurrentTime(nextSimTime);
        simulationRepository.save(sim);

        // Apply active operating schedule if controlMode is MANUAL
        if (cfg.getControlMode() == HvacControlMode.MANUAL) {
            scheduleService.findMatchingActiveSchedule(sim.getId(), nextSimTime).ifPresent(sched -> {
                if (cfg.getOperatingMode() != sched.getOperatingMode()
                        || cfg.getTargetTemperature().compareTo(sched.getTargetTemperature()) != 0) {
                    cfg.setOperatingMode(sched.getOperatingMode());
                    cfg.setTargetTemperature(sched.getTargetTemperature());
                    configurationRepository.save(cfg);
                }
            });
        }

        double deterministicWave = Math.sin((nextTick + (sim.getDeterministicSeed() != null ? sim.getDeterministicSeed() : 0)) * 0.45);
        HvacScenario scenario = sim.getScenario();

        // 1. Target outdoor & occupancy conditions per scenario
        double baseOutdoorTemp = switch (scenario) {
            case HOT_WEATHER -> 37.5;
            case HIGH_HUMIDITY -> 31.0;
            case EQUIPMENT_FAULT -> 32.5;
            default -> 30.5;
        } + deterministicWave * 0.8;

        double baseOutdoorHum = switch (scenario) {
            case HIGH_HUMIDITY -> 86.0;
            case HOT_WEATHER -> 58.0;
            default -> 68.0;
        } + deterministicWave * 1.5;

        int targetOccupancy = switch (scenario) {
            case HIGH_OCCUPANCY -> 260;
            case POOR_AIR_QUALITY -> 210;
            case NORMAL_OPERATION -> 115;
            case HOT_WEATHER -> 145;
            case HIGH_HUMIDITY -> 130;
            case EQUIPMENT_FAULT -> 125;
        } + (int) Math.round(deterministicWave * 12.0);
        int nextOccupancy = clampInt(
                (int) Math.round(prev.getOccupancy() + clampDouble(targetOccupancy - prev.getOccupancy(), -18.0, 18.0)),
                10, 450);

        // 2. Equipment fault factor
        List<HvacEquipment> equipments = equipmentRepository.findAllByDeletedAtIsNullOrderByEquipmentCodeAsc();
        long faultCount = equipments.stream().filter(e -> e.getOperatingStatus() == HvacOperatingStatus.FAULT).count();
        boolean faultActive = scenario == HvacScenario.EQUIPMENT_FAULT || faultCount > 0;
        double hvacEfficiency = faultActive ? 0.30 : 1.0;

        // 3. Temperature physics (bounded delta max ±0.6°C per tick for smooth continuity)
        double temp = prev.getTemperature().doubleValue();
        double targetTemp = cfg.getTargetTemperature().doubleValue();
        double fanFactor = levelFactor(cfg.getFanLevel());
        double ventFactor = levelFactor(cfg.getVentilationLevel());

        double outdoorGain = (baseOutdoorTemp - temp) * 0.045;
        double occupancyHeat = (nextOccupancy / 100.0) * 0.22;
        double hvacThermalEffect = switch (cfg.getOperatingMode()) {
            case COOLING, AUTO -> {
                double diff = temp - targetTemp;
                yield diff > 0 ? -Math.min(0.65, diff * 0.22 * fanFactor) * hvacEfficiency : 0.05;
            }
            case HEATING -> {
                double diff = targetTemp - temp;
                yield diff > 0 ? Math.min(0.55, diff * 0.20 * fanFactor) * hvacEfficiency : -0.04;
            }
            case FAN_ONLY -> -0.03 * fanFactor;
            case OFF -> 0.0;
        };
        double deltaTemp = clampDouble(outdoorGain + occupancyHeat + hvacThermalEffect, -0.60, 0.60);
        double nextTemp = clampDouble(temp + deltaTemp, 16.0, 38.0);

        // 4. Humidity physics (bounded delta ±1.5% per tick)
        double hum = prev.getHumidity().doubleValue();
        double dehumidify = (cfg.getOperatingMode() == HvacOperatingMode.COOLING
                || cfg.getOperatingMode() == HvacOperatingMode.AUTO)
                ? -1.1 * hvacEfficiency * fanFactor : 0.0;
        double humGain = (baseOutdoorHum - hum) * 0.04 + (nextOccupancy / 200.0) * 0.35;
        double nextHum = clampDouble(hum + clampDouble(humGain + dehumidify, -1.5, 1.5), 30.0, 92.0);

        // 5. CO2 physics (bounded delta ±45 ppm per tick)
        int co2 = prev.getCo2();
        double co2Generation = nextOccupancy * 0.45 + (scenario == HvacScenario.POOR_AIR_QUALITY ? 32.0 : 0.0);
        double ventilationClear = (cfg.getOperatingMode() == HvacOperatingMode.OFF ? 0.15 : ventFactor) * 52.0;
        double deltaCo2 = clampDouble(co2Generation - ventilationClear + (420 - co2) * 0.03, -45.0, 45.0);
        int nextCo2 = clampInt((int) Math.round(co2 + deltaCo2), 380, 2200);

        // 6. AQI derived from CO2 & humidity
        int nextAqi = clampInt((int) Math.round(25 + Math.max(0, nextCo2 - 400) * 0.11 + Math.max(0, nextHum - 65) * 0.8), 15, 250);

        // 7. Cooling Load & Energy Consumption (kW / kWh)
        double coolingLoad = switch (cfg.getOperatingMode()) {
            case OFF -> 0.0;
            case FAN_ONLY -> 12.0 * fanFactor;
            case COOLING, AUTO, HEATING -> {
                double baseLoad = 45.0 + Math.max(0.0, nextTemp - targetTemp) * 18.0 + (nextOccupancy * 0.22);
                yield clampDouble(baseLoad * fanFactor * (faultActive ? 1.25 : 1.0), 18.0, 320.0);
            }
        };
        double energy = coolingLoad * (0.85 + 0.15 * ventFactor);
        double nextEnergy = clampDouble(prev.getEnergyConsumption().doubleValue()
                + clampDouble(energy - prev.getEnergyConsumption().doubleValue(), -18.0, 18.0), 4.0, 340.0);

        HvacOperatingStatus opStatus = faultActive
                ? HvacOperatingStatus.WARNING
                : (cfg.getOperatingMode() == HvacOperatingMode.OFF ? HvacOperatingStatus.STOPPED : HvacOperatingStatus.RUNNING);

        HvacSensorData nextSensor = HvacSensorData.builder()
                .simulation(sim)
                .temperature(bd(nextTemp))
                .humidity(bd(nextHum))
                .co2(nextCo2)
                .occupancy(nextOccupancy)
                .outdoorTemperature(bd(baseOutdoorTemp))
                .outdoorHumidity(bd(baseOutdoorHum))
                .airQualityIndex(nextAqi)
                .energyConsumption(bd(nextEnergy))
                .coolingLoad(bd(coolingLoad))
                .targetTemperature(cfg.getTargetTemperature())
                .operatingMode(cfg.getOperatingMode())
                .operatingStatus(opStatus)
                .recordedAt(LocalDateTime.now())
                .build();
        nextSensor = sensorDataRepository.save(nextSensor);

        anomalyService.evaluateAndRecord(sim, cfg, nextSensor, prev);

        // Prune old simulated sensor data according to retention policy
        if (nextTick % 20 == 0 && cfg.getSensorRetentionHours() != null && cfg.getSensorRetentionHours() > 0) {
            sensorDataRepository.deleteOlderThan(sim.getId(),
                    LocalDateTime.now().minusHours(cfg.getSensorRetentionHours()));
        }

        return nextSensor;
    }

    public HvacSimulation getOrCreateSimulation() {
        return simulationRepository.findTopByOrderByIdAsc()
                .orElseGet(() -> simulationRepository.save(HvacSimulation.builder()
                        .scenario(HvacScenario.NORMAL_OPERATION)
                        .simulationStatus(HvacSimulationStatus.STOPPED)
                        .simulationSpeed(1)
                        .currentTime(LocalDateTime.now())
                        .deterministicSeed(2026L)
                        .tickCount(0L)
                        .build()));
    }

    public HvacConfiguration getOrCreateConfiguration(HvacSimulation sim) {
        return configurationRepository.findTopBySimulationIdOrderByIdAsc(sim.getId())
                .orElseGet(() -> configurationRepository.save(HvacConfiguration.builder()
                        .simulation(sim)
                        .operatingMode(HvacOperatingMode.COOLING)
                        .targetTemperature(new BigDecimal("24.00"))
                        .fanLevel(HvacLevel.MEDIUM)
                        .ventilationLevel(HvacLevel.MEDIUM)
                        .operatingSchedule("07:30 - 22:00")
                        .controlMode(HvacControlMode.AI_ASSISTED)
                        .build()));
    }

    private HvacSensorData createBaselineSensorData(HvacSimulation sim, HvacConfiguration cfg) {
        return sensorDataRepository.save(HvacSensorData.builder()
                .simulation(sim)
                .temperature(new BigDecimal("25.20"))
                .humidity(new BigDecimal("60.00"))
                .co2(620)
                .occupancy(110)
                .outdoorTemperature(new BigDecimal("31.50"))
                .outdoorHumidity(new BigDecimal("68.00"))
                .airQualityIndex(52)
                .energyConsumption(new BigDecimal("88.50"))
                .coolingLoad(new BigDecimal("92.00"))
                .targetTemperature(cfg.getTargetTemperature())
                .operatingMode(cfg.getOperatingMode())
                .operatingStatus(HvacOperatingStatus.RUNNING)
                .recordedAt(LocalDateTime.now())
                .build());
    }

    public void recordOperation(HvacSimulation sim, HvacConfiguration cfg, String source, String explanation) {
        String snapshot;
        try {
            snapshot = objectMapper.writeValueAsString(Map.of(
                    "operatingMode", cfg.getOperatingMode().name(),
                    "targetTemperature", cfg.getTargetTemperature(),
                    "fanLevel", cfg.getFanLevel().name(),
                    "ventilationLevel", cfg.getVentilationLevel().name(),
                    "controlMode", cfg.getControlMode().name()
            ));
        } catch (Exception ex) {
            snapshot = "{}";
        }
        operationHistoryRepository.save(HvacOperationHistory.builder()
                .simulation(sim)
                .configurationSnapshot(snapshot)
                .decisionSource(source)
                .explanation(explanation)
                .actorUsername(SecurityUtils.getCurrentUsernameOrSystem())
                .build());
    }

    private double levelFactor(HvacLevel level) {
        if (level == null) return 1.0;
        return switch (level) {
            case LOW -> 0.72;
            case MEDIUM, AUTO -> 1.0;
            case HIGH -> 1.32;
        };
    }

    private double clampDouble(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    private int clampInt(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    public static HvacDtos.SensorDataResponse toSensorDto(HvacSensorData s) {
        return HvacDtos.SensorDataResponse.builder()
                .id(s.getId())
                .equipmentId(s.getEquipment() != null ? s.getEquipment().getId() : null)
                .equipmentCode(s.getEquipment() != null ? s.getEquipment().getEquipmentCode() : null)
                .temperature(s.getTemperature())
                .humidity(s.getHumidity())
                .co2(s.getCo2())
                .occupancy(s.getOccupancy())
                .outdoorTemperature(s.getOutdoorTemperature())
                .outdoorHumidity(s.getOutdoorHumidity())
                .airQualityIndex(s.getAirQualityIndex())
                .energyConsumption(s.getEnergyConsumption())
                .coolingLoad(s.getCoolingLoad())
                .targetTemperature(s.getTargetTemperature())
                .operatingMode(s.getOperatingMode())
                .operatingStatus(s.getOperatingStatus())
                .recordedAt(s.getRecordedAt())
                .build();
    }

    public static HvacDtos.ConfigurationResponse toConfigDto(HvacConfiguration c) {
        return HvacDtos.ConfigurationResponse.builder()
                .id(c.getId())
                .simulationId(c.getSimulation().getId())
                .operatingMode(c.getOperatingMode())
                .targetTemperature(c.getTargetTemperature())
                .fanLevel(c.getFanLevel())
                .ventilationLevel(c.getVentilationLevel())
                .operatingSchedule(c.getOperatingSchedule())
                .controlMode(c.getControlMode())
                .minTargetTemp(c.getMinTargetTemp())
                .maxTargetTemp(c.getMaxTargetTemp())
                .maxHumidity(c.getMaxHumidity())
                .maxCo2(c.getMaxCo2())
                .maxFanLevel(c.getMaxFanLevel())
                .allowedOperatingModes(c.getAllowedOperatingModes())
                .allowedStartHour(c.getAllowedStartHour())
                .allowedEndHour(c.getAllowedEndHour())
                .maxEnergyConsumption(c.getMaxEnergyConsumption())
                .aiDecisionIntervalSeconds(c.getAiDecisionIntervalSeconds())
                .sensorRetentionHours(c.getSensorRetentionHours())
                .updatedAt(c.getUpdatedAt())
                .build();
    }
}
