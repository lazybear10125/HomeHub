package com.buildingcare.repository;

import com.buildingcare.entity.HvacSimulation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface HvacSimulationRepository extends JpaRepository<HvacSimulation, Long> {
    Optional<HvacSimulation> findTopByOrderByIdAsc();
}
