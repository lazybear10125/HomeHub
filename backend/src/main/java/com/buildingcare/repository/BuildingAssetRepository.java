package com.buildingcare.repository;

import com.buildingcare.entity.BuildingAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BuildingAssetRepository extends JpaRepository<BuildingAsset, Long> {
    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    @Query("SELECT a FROM BuildingAsset a LEFT JOIN FETCH a.building b ORDER BY a.code ASC")
    List<BuildingAsset> findAllWithBuildingOrderByCode();
}
