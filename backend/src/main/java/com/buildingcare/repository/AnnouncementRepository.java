package com.buildingcare.repository;

import com.buildingcare.entity.Announcement;
import com.buildingcare.entity.enums.AnnouncementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    boolean existsByTitle(String title);

    @Query("SELECT a FROM Announcement a LEFT JOIN FETCH a.targetApartment apt JOIN FETCH a.createdBy u WHERE a.id = :id")
    Optional<Announcement> findByIdWithDetails(@Param("id") Long id);

    default Page<Announcement> searchAnnouncements(String keyword,
                                                   AnnouncementType type,
                                                   Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchAnnouncementsByPattern(hasKeyword, pattern, type, pageable);
    }

    default Page<Announcement> searchVisibleAnnouncements(String keyword,
                                                          AnnouncementType type,
                                                          Collection<Long> apartmentIds,
                                                          Collection<String> roleNames,
                                                          Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        boolean hasApartments = apartmentIds != null && !apartmentIds.isEmpty();
        Collection<Long> safeApartmentIds = hasApartments ? apartmentIds : List.of(-1L);
        boolean hasRoles = roleNames != null && !roleNames.isEmpty();
        Set<String> safeRoleNames = hasRoles
                ? roleNames.stream().map(r -> r.toUpperCase(Locale.ROOT)).collect(Collectors.toSet())
                : Set.of("__NONE__");
        return searchVisibleAnnouncementsByPattern(
                hasKeyword, pattern, type, hasApartments, safeApartmentIds, hasRoles, safeRoleNames, pageable);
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

    @Query(value = """
            SELECT a FROM Announcement a LEFT JOIN FETCH a.targetApartment apt JOIN FETCH a.createdBy u
            WHERE (:hasKeyword = false OR LOWER(a.title) LIKE :pattern
                   OR LOWER(a.content) LIKE :pattern)
              AND (:type IS NULL OR a.announcementType = :type)
              AND (
                   a.targetType = com.buildingcare.entity.enums.AnnouncementTargetType.ALL_RESIDENTS
                   OR (:hasApartments = true AND a.targetType = com.buildingcare.entity.enums.AnnouncementTargetType.APARTMENT AND apt.id IN :apartmentIds)
                   OR (:hasRoles = true AND a.targetType = com.buildingcare.entity.enums.AnnouncementTargetType.ROLE AND UPPER(a.targetRole) IN :roleNames)
              )
            """,
            countQuery = """
            SELECT COUNT(a) FROM Announcement a LEFT JOIN a.targetApartment apt
            WHERE (:hasKeyword = false OR LOWER(a.title) LIKE :pattern
                   OR LOWER(a.content) LIKE :pattern)
              AND (:type IS NULL OR a.announcementType = :type)
              AND (
                   a.targetType = com.buildingcare.entity.enums.AnnouncementTargetType.ALL_RESIDENTS
                   OR (:hasApartments = true AND a.targetType = com.buildingcare.entity.enums.AnnouncementTargetType.APARTMENT AND apt.id IN :apartmentIds)
                   OR (:hasRoles = true AND a.targetType = com.buildingcare.entity.enums.AnnouncementTargetType.ROLE AND UPPER(a.targetRole) IN :roleNames)
              )
            """)
    Page<Announcement> searchVisibleAnnouncementsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                                           @Param("pattern") String pattern,
                                                           @Param("type") AnnouncementType type,
                                                           @Param("hasApartments") boolean hasApartments,
                                                           @Param("apartmentIds") Collection<Long> apartmentIds,
                                                           @Param("hasRoles") boolean hasRoles,
                                                           @Param("roleNames") Collection<String> roleNames,
                                                           Pageable pageable);
}
