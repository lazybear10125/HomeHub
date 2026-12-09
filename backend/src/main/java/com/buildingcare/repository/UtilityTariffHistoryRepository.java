package com.buildingcare.repository;

import com.buildingcare.entity.UtilityTariffHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UtilityTariffHistoryRepository extends JpaRepository<UtilityTariffHistory, Long> {
    List<UtilityTariffHistory> findByTariffIdOrderByCreatedAtDesc(Long tariffId);
    List<UtilityTariffHistory> findTop50ByOrderByCreatedAtDesc();
}
