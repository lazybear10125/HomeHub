package com.buildingcare.repository;

import com.buildingcare.entity.Building;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BuildingRepository extends JpaRepository<Building, Long> {
    Optional<Building> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
    List<Building> findAllByOrderByCodeAsc();
}
