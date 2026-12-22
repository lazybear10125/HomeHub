package com.buildingcare.repository;

import com.buildingcare.entity.Floor;
import com.buildingcare.entity.enums.FloorZoneType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FloorRepository extends JpaRepository<Floor, Long> {
    boolean existsByFloorNumber(Integer floorNumber);
    boolean existsByBuildingIdAndFloorNumber(Long buildingId, Integer floorNumber);
    Optional<Floor> findByFloorNumber(Integer floorNumber);
    Optional<Floor> findByBuildingIdAndFloorNumber(Long buildingId, Integer floorNumber);
    List<Floor> findAllByOrderByFloorNumberAsc();
    List<Floor> findByBuildingIdOrderByFloorNumberAsc(Long buildingId);
    long countByZoneType(FloorZoneType zoneType);
}
