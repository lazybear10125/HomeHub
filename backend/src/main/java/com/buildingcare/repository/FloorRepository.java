package com.buildingcare.repository;

import com.buildingcare.entity.Floor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FloorRepository extends JpaRepository<Floor, Long> {
    boolean existsByFloorNumber(Integer floorNumber);
    Optional<Floor> findByFloorNumber(Integer floorNumber);
    List<Floor> findAllByOrderByFloorNumberAsc();
}
