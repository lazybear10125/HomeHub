package com.buildingcare.service.hvac;

import com.buildingcare.entity.HvacSimulation;
import com.buildingcare.entity.enums.HvacSimulationStatus;
import com.buildingcare.repository.HvacSimulationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
@RequiredArgsConstructor
public class HvacScheduler {

    private final HvacSimulationRepository simulationRepository;
    private final HvacSimulationService simulationService;
    private final HvacAiService aiService;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Scheduled(fixedDelay = 5000)
    public void tickIfRunning() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        try {
            HvacSimulation sim = simulationRepository.findTopByOrderByIdAsc().orElse(null);
            if (sim == null || sim.getSimulationStatus() != HvacSimulationStatus.RUNNING) {
                return;
            }
            simulationService.stepSimulationTick();
            aiService.runAutomaticOptimizationIfDue();
        } catch (Exception ex) {
            log.warn("Non-fatal error in HvacScheduler tick: {}", ex.getMessage());
        } finally {
            running.set(false);
        }
    }
}
