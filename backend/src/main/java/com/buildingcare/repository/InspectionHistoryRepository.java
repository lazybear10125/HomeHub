package com.buildingcare.repository;

import com.buildingcare.entity.InspectionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InspectionHistoryRepository extends JpaRepository<InspectionHistory, Long> {
    @Query("""
            SELECT h FROM InspectionHistory h
            LEFT JOIN FETCH h.actor a
            WHERE h.inspectionRequest.id = :reqId
            ORDER BY h.createdAt DESC
            """)
    List<InspectionHistory> findByInspectionRequestIdWithActor(@Param("reqId") Long reqId);
}
