package com.buildingcare.repository;

import com.buildingcare.entity.InspectionChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InspectionChecklistItemRepository extends JpaRepository<InspectionChecklistItem, Long> {
    List<InspectionChecklistItem> findByInspectionRequestIdOrderByItemOrderAsc(Long inspectionRequestId);
    void deleteByInspectionRequestId(Long inspectionRequestId);
}
