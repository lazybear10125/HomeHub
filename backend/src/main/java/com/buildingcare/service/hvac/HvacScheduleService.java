package com.buildingcare.service.hvac;

import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.HvacConfiguration;
import com.buildingcare.entity.HvacOperatingSchedule;
import com.buildingcare.entity.HvacOperationHistory;
import com.buildingcare.entity.HvacSimulation;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class HvacScheduleService {

    private final HvacOperatingScheduleRepository scheduleRepository;
    private final HvacSimulationRepository simulationRepository;
    private final HvacConfigurationRepository configurationRepository;
    private final HvacOperationHistoryRepository operationHistoryRepository;

    @Transactional(readOnly = true)
    public List<HvacDtos.ScheduleResponse> listAll() {
        HvacSimulation sim = getOrCreateSimulation();
        return scheduleRepository.findBySimulationIdOrderByStartTimeAscIdAsc(sim.getId()).stream()
                .map(HvacScheduleService::toDto)
                .toList();
    }

    @Transactional
    public HvacDtos.ScheduleResponse create(HvacDtos.ScheduleRequest req) {
        HvacSimulation sim = getOrCreateSimulation();
        HvacConfiguration cfg = configurationRepository.findTopBySimulationIdOrderByIdAsc(sim.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Chưa có cấu hình HVAC"));
        validateScheduleRequest(req, cfg, sim.getId(), null);

        HvacOperatingSchedule schedule = HvacOperatingSchedule.builder()
                .simulation(sim)
                .scheduleName(req.getScheduleName().trim())
                .dayOfWeek(req.getDayOfWeek().trim().toUpperCase(Locale.ROOT))
                .startTime(req.getStartTime())
                .endTime(req.getEndTime())
                .operatingMode(req.getOperatingMode())
                .targetTemperature(req.getTargetTemperature())
                .holiday(req.isHoliday())
                .enabled(req.getEnabled() == null || req.getEnabled())
                .build();
        schedule = scheduleRepository.save(schedule);
        recordScheduleChange(sim, "Tạo lịch vận hành: " + schedule.getScheduleName()
                + " (" + schedule.getStartTime() + "-" + schedule.getEndTime() + ", "
                + schedule.getOperatingMode() + " " + schedule.getTargetTemperature() + "°C)");
        return toDto(schedule);
    }

    @Transactional
    public HvacDtos.ScheduleResponse update(Long id, HvacDtos.ScheduleRequest req) {
        HvacOperatingSchedule schedule = scheduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch vận hành"));
        HvacSimulation sim = schedule.getSimulation();
        HvacConfiguration cfg = configurationRepository.findTopBySimulationIdOrderByIdAsc(sim.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Chưa có cấu hình HVAC"));
        validateScheduleRequest(req, cfg, sim.getId(), id);

        schedule.setScheduleName(req.getScheduleName().trim());
        schedule.setDayOfWeek(req.getDayOfWeek().trim().toUpperCase(Locale.ROOT));
        schedule.setStartTime(req.getStartTime());
        schedule.setEndTime(req.getEndTime());
        schedule.setOperatingMode(req.getOperatingMode());
        schedule.setTargetTemperature(req.getTargetTemperature());
        schedule.setHoliday(req.isHoliday());
        if (req.getEnabled() != null) {
            schedule.setEnabled(req.getEnabled());
        }
        schedule = scheduleRepository.save(schedule);
        recordScheduleChange(sim, "Cập nhật lịch vận hành: " + schedule.getScheduleName());
        return toDto(schedule);
    }

    @Transactional
    public void delete(Long id) {
        HvacOperatingSchedule schedule = scheduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch vận hành"));
        HvacSimulation sim = schedule.getSimulation();
        scheduleRepository.delete(schedule);
        recordScheduleChange(sim, "Xóa lịch vận hành: " + schedule.getScheduleName());
    }

    @Transactional(readOnly = true)
    public Optional<HvacOperatingSchedule> findMatchingActiveSchedule(Long simulationId, LocalDateTime simTime) {
        LocalTime time = simTime.toLocalTime();
        DayOfWeek dow = simTime.getDayOfWeek();
        return scheduleRepository.findBySimulationIdAndEnabledTrueOrderByStartTimeAsc(simulationId).stream()
                .filter(s -> matchesDay(s.getDayOfWeek(), dow))
                .filter(s -> !time.isBefore(s.getStartTime()) && time.isBefore(s.getEndTime()))
                .findFirst();
    }

    private void validateScheduleRequest(HvacDtos.ScheduleRequest req, HvacConfiguration cfg,
                                         Long simulationId, Long excludeId) {
        if (!req.getStartTime().isBefore(req.getEndTime())) {
            throw new BusinessException("Giờ bắt đầu phải trước giờ kết thúc");
        }
        if (req.getTargetTemperature().compareTo(cfg.getMinTargetTemp()) < 0
                || req.getTargetTemperature().compareTo(cfg.getMaxTargetTemp()) > 0) {
            throw new BusinessException(String.format("Nhiệt độ lịch %s°C phải nằm trong giới hạn %s°C – %s°C",
                    req.getTargetTemperature(), cfg.getMinTargetTemp(), cfg.getMaxTargetTemp()));
        }
        String day = req.getDayOfWeek().trim().toUpperCase(Locale.ROOT);
        boolean enabled = req.getEnabled() == null || req.getEnabled();
        if (!enabled) {
            return;
        }
        List<HvacOperatingSchedule> existing = scheduleRepository.findBySimulationIdAndEnabledTrueOrderByStartTimeAsc(simulationId);
        for (HvacOperatingSchedule other : existing) {
            if (excludeId != null && other.getId().equals(excludeId)) {
                continue;
            }
            if (other.isHoliday() != req.isHoliday()) {
                continue;
            }
            if (daysOverlap(day, other.getDayOfWeek())
                    && timesOverlap(req.getStartTime(), req.getEndTime(), other.getStartTime(), other.getEndTime())) {
                throw new ConflictException("Khung giờ bị trùng với lịch \"" + other.getScheduleName()
                        + "\" (" + other.getStartTime() + " – " + other.getEndTime() + ")");
            }
        }
    }

    private boolean timesOverlap(LocalTime s1, LocalTime e1, LocalTime s2, LocalTime e2) {
        return s1.isBefore(e2) && s2.isBefore(e1);
    }

    private boolean daysOverlap(String d1, String d2) {
        if ("ALL".equals(d1) || "ALL".equals(d2) || d1.equals(d2)) {
            return true;
        }
        if ("WEEKDAYS".equals(d1)) {
            return List.of("MON", "TUE", "WED", "THU", "FRI").contains(d2);
        }
        if ("WEEKDAYS".equals(d2)) {
            return List.of("MON", "TUE", "WED", "THU", "FRI").contains(d1);
        }
        if ("WEEKENDS".equals(d1)) {
            return List.of("SAT", "SUN").contains(d2);
        }
        if ("WEEKENDS".equals(d2)) {
            return List.of("SAT", "SUN").contains(d1);
        }
        return false;
    }

    private boolean matchesDay(String ruleDay, DayOfWeek dow) {
        String d = ruleDay == null ? "ALL" : ruleDay.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(d)) return true;
        if ("WEEKDAYS".equals(d)) return dow.getValue() <= 5;
        if ("WEEKENDS".equals(d)) return dow.getValue() >= 6;
        return dow.name().startsWith(d);
    }

    private void recordScheduleChange(HvacSimulation sim, String explanation) {
        operationHistoryRepository.save(HvacOperationHistory.builder()
                .simulation(sim)
                .decisionSource("SCHEDULE")
                .explanation(explanation)
                .actorUsername(SecurityUtils.getCurrentUsernameOrSystem())
                .build());
    }

    private HvacSimulation getOrCreateSimulation() {
        return simulationRepository.findTopByOrderByIdAsc()
                .orElseThrow(() -> new ResourceNotFoundException("Chưa khởi tạo phiên mô phỏng HVAC"));
    }

    public static HvacDtos.ScheduleResponse toDto(HvacOperatingSchedule s) {
        return HvacDtos.ScheduleResponse.builder()
                .id(s.getId())
                .scheduleName(s.getScheduleName())
                .dayOfWeek(s.getDayOfWeek())
                .startTime(s.getStartTime())
                .endTime(s.getEndTime())
                .operatingMode(s.getOperatingMode())
                .targetTemperature(s.getTargetTemperature())
                .holiday(s.isHoliday())
                .enabled(s.isEnabled())
                .build();
    }
}
