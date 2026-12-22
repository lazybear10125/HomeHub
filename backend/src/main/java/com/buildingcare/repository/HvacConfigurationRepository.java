package com.buildingcare.repository;

import com.buildingcare.entity.HvacConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface HvacConfigurationRepository extends JpaRepository<HvacConfiguration, Long> {
    Optional<HvacConfiguration> findTopBySimulationIdOrderByIdAsc(Long simulationId);
}
