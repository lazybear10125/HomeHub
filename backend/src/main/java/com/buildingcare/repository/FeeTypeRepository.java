package com.buildingcare.repository;

import com.buildingcare.entity.FeeType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FeeTypeRepository extends JpaRepository<FeeType, Long> {
    boolean existsByCode(String code);
    Optional<FeeType> findByCode(String code);
    List<FeeType> findByActiveTrueOrderByNameAsc();
    List<FeeType> findAllByOrderByActiveDescNameAsc();
}
