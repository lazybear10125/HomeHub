package com.buildingcare.repository;

import com.buildingcare.entity.Announcement;
import com.buildingcare.entity.enums.AnnouncementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Locale;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    boolean existsByTitle(String title);

    default Page<Announcement> searchAnnouncements(String keyword,
                                                   AnnouncementType type,
                                                   Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchAnnouncementsByPattern(hasKeyword, pattern, type, pageable);
    }

    @Query(value = """
            SELECT a FROM Announcement a LEFT JOIN FETCH a.targetApartment apt JOIN FETCH a.createdBy u
            WHERE (:hasKeyword = false OR LOWER(a.title) LIKE :pattern
                   OR LOWER(a.content) LIKE :pattern)
              AND (:type IS NULL OR a.announcementType = :type)
            """,
            countQuery = """
            SELECT COUNT(a) FROM Announcement a
            WHERE (:hasKeyword = false OR LOWER(a.title) LIKE :pattern
                   OR LOWER(a.content) LIKE :pattern)
              AND (:type IS NULL OR a.announcementType = :type)
            """)
    Page<Announcement> searchAnnouncementsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                                    @Param("pattern") String pattern,
                                                    @Param("type") AnnouncementType type,
                                                    Pageable pageable);
}
