package com.buildingcare.repository;

import com.buildingcare.entity.AcceptanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AcceptanceRecordRepository extends JpaRepository<AcceptanceRecord, Long> {
    boolean existsByRecordCode(String recordCode);

    @Query("""
            SELECT ar FROM AcceptanceRecord ar
            LEFT JOIN FETCH ar.preparedBy pb
            LEFT JOIN FETCH ar.approvedBy ab
            WHERE ar.inspectionRequest.id = :reqId
            ORDER BY ar.roundNumber DESC, ar.createdAt DESC
            """)
    List<AcceptanceRecord> findByInspectionRequestIdOrderByRoundDesc(@Param("reqId") Long reqId);

    Optional<AcceptanceRecord> findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(Long inspectionRequestId);
}
