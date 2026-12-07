package com.buildingcare.repository;

import com.buildingcare.entity.ComplaintCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComplaintCategoryRepository extends JpaRepository<ComplaintCategory, Long> {
    Optional<ComplaintCategory> findByCode(String code);
    List<ComplaintCategory> findByActiveTrueOrderByNameAsc();
}
