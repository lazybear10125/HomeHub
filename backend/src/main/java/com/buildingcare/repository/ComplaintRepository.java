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

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    boolean existsByApartmentId(Long apartmentId);

    boolean existsByCode(String code);

    long countByStatus(ComplaintStatus status);

    @Query(value = """
            SELECT c FROM Complaint c
            JOIN FETCH c.apartment a
            JOIN FETCH c.resident r
            JOIN FETCH c.category cat
            WHERE (:keyword IS NULL OR LOWER(c.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(c.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.apartmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(r.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')))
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
            WHERE (:keyword IS NULL OR LOWER(c.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(c.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.apartmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(r.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:status IS NULL OR c.status = :status)
              AND (:priority IS NULL OR c.priority = :priority)
              AND (:categoryId IS NULL OR cat.id = :categoryId)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:residentId IS NULL OR r.id = :residentId)
            """)
    Page<Complaint> searchComplaints(@Param("keyword") String keyword,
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
