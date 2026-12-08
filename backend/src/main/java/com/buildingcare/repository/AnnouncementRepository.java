package com.buildingcare.repository;

import com.buildingcare.entity.Announcement;
import com.buildingcare.entity.enums.AnnouncementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    boolean existsByTitle(String title);
    @Query(value = """
            SELECT a FROM Announcement a LEFT JOIN FETCH a.targetApartment apt JOIN FETCH a.createdBy u
            WHERE (:keyword IS NULL OR LOWER(a.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.content) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:type IS NULL OR a.announcementType = :type)
            """,
            countQuery = """
            SELECT COUNT(a) FROM Announcement a
            WHERE (:keyword IS NULL OR LOWER(a.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.content) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:type IS NULL OR a.announcementType = :type)
            """)
    Page<Announcement> searchAnnouncements(@Param("keyword") String keyword,
                                           @Param("type") AnnouncementType type,
                                           Pageable pageable);
}
