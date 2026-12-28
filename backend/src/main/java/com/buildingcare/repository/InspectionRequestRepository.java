package com.buildingcare.repository;

import com.buildingcare.entity.InspectionRequest;
import com.buildingcare.entity.enums.InspectionStatus;
import com.buildingcare.entity.enums.InspectionWorkType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Locale;
import java.util.Optional;

public interface InspectionRequestRepository extends JpaRepository<InspectionRequest, Long> {

    boolean existsByRequestCode(String requestCode);

    Optional<InspectionRequest> findByRequestCode(String requestCode);

    @Query("""
            SELECT r FROM InspectionRequest r
            LEFT JOIN FETCH r.asset a
            LEFT JOIN FETCH r.complaint c
            LEFT JOIN FETCH r.maintenanceSchedule ms
            LEFT JOIN FETCH r.floor f
            LEFT JOIN FETCH r.assignedTechnician t
            LEFT JOIN FETCH r.inspector insp
            LEFT JOIN FETCH r.createdBy cb
            WHERE r.id = :id
            """)
    Optional<InspectionRequest> findByIdWithDetails(@Param("id") Long id);

    default Page<InspectionRequest> search(
            String keyword,
            InspectionStatus status,
            InspectionWorkType workType,
            Long floorId,
            Long assetId,
            Long technicianId,
            Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchByPattern(hasKeyword, pattern, status, workType, floorId, assetId, technicianId, pageable);
    }

    @Query(value = """
            SELECT r FROM InspectionRequest r
            LEFT JOIN FETCH r.asset a
            LEFT JOIN FETCH r.floor f
            LEFT JOIN FETCH r.assignedTechnician t
            LEFT JOIN FETCH r.inspector insp
            WHERE (:hasKeyword = false OR LOWER(r.requestCode) LIKE :pattern
                   OR LOWER(r.title) LIKE :pattern
                   OR LOWER(COALESCE(r.locationDetail, '')) LIKE :pattern)
              AND (:status IS NULL OR r.status = :status)
              AND (:workType IS NULL OR r.workType = :workType)
              AND (:floorId IS NULL OR f.id = :floorId)
              AND (:assetId IS NULL OR a.id = :assetId)
              AND (:technicianId IS NULL OR t.id = :technicianId)
            ORDER BY r.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(r) FROM InspectionRequest r
            LEFT JOIN r.asset a
            LEFT JOIN r.floor f
            LEFT JOIN r.assignedTechnician t
            WHERE (:hasKeyword = false OR LOWER(r.requestCode) LIKE :pattern
                   OR LOWER(r.title) LIKE :pattern
                   OR LOWER(COALESCE(r.locationDetail, '')) LIKE :pattern)
              AND (:status IS NULL OR r.status = :status)
              AND (:workType IS NULL OR r.workType = :workType)
              AND (:floorId IS NULL OR f.id = :floorId)
              AND (:assetId IS NULL OR a.id = :assetId)
              AND (:technicianId IS NULL OR t.id = :technicianId)
            """)
    Page<InspectionRequest> searchByPattern(
            @Param("hasKeyword") boolean hasKeyword,
            @Param("pattern") String pattern,
            @Param("status") InspectionStatus status,
            @Param("workType") InspectionWorkType workType,
            @Param("floorId") Long floorId,
            @Param("assetId") Long assetId,
            @Param("technicianId") Long technicianId,
            Pageable pageable);

    long countByStatus(InspectionStatus status);

    long countByAssignedTechnicianId(Long technicianId);

    long countByAssignedTechnicianIdAndStatus(Long technicianId, InspectionStatus status);
}
