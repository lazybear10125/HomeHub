package com.buildingcare.repository;

import com.buildingcare.entity.Complaint;
import com.buildingcare.entity.enums.ComplaintPriority;
import com.buildingcare.entity.enums.ComplaintStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Locale;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    boolean existsByApartmentId(Long apartmentId);

    boolean existsByCode(String code);

    long countByStatus(ComplaintStatus status);

    default Page<Complaint> searchComplaints(String keyword,
                                             ComplaintStatus status,
                                             ComplaintPriority priority,
                                             Long categoryId,
                                             Long apartmentId,
                                             Long residentId,
                                             Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchComplaintsByPattern(hasKeyword, pattern, status, priority, categoryId, apartmentId, residentId, pageable);
    }

    @Query(value = """
            SELECT c FROM Complaint c
            JOIN FETCH c.apartment a
            JOIN FETCH c.resident r
            JOIN FETCH c.category cat
            WHERE (:hasKeyword = false OR LOWER(c.code) LIKE :pattern
                   OR LOWER(c.title) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(r.fullName) LIKE :pattern)
              AND (:status IS NULL OR c.status = :status)
              AND (:priority IS NULL OR c.priority = :priority)
              AND (:categoryId IS NULL OR cat.id = :categoryId)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:residentId IS NULL OR r.id = :residentId)
            """,
            countQuery = """
            SELECT COUNT(c) FROM Complaint c
            JOIN c.apartment a
            JOIN c.resident r
            JOIN c.category cat
            WHERE (:hasKeyword = false OR LOWER(c.code) LIKE :pattern
                   OR LOWER(c.title) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(r.fullName) LIKE :pattern)
              AND (:status IS NULL OR c.status = :status)
              AND (:priority IS NULL OR c.priority = :priority)
              AND (:categoryId IS NULL OR cat.id = :categoryId)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:residentId IS NULL OR r.id = :residentId)
            """)
    Page<Complaint> searchComplaintsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                              @Param("pattern") String pattern,
                                              @Param("status") ComplaintStatus status,
                                              @Param("priority") ComplaintPriority priority,
                                              @Param("categoryId") Long categoryId,
                                              @Param("apartmentId") Long apartmentId,
                                              @Param("residentId") Long residentId,
                                              Pageable pageable);

    @Query("SELECT cat.name, COUNT(c) FROM Complaint c JOIN c.category cat GROUP BY cat.name")
    List<Object[]> countGroupByCategory();

    @Query("SELECT COUNT(c) FROM Complaint c WHERE c.apartment.id IN :apartmentIds AND c.status IN :statuses")
    long countByApartmentIdsAndStatusIn(@Param("apartmentIds") List<Long> apartmentIds,
                                        @Param("statuses") List<ComplaintStatus> statuses);
}
