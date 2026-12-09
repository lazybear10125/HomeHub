package com.buildingcare.repository;

import com.buildingcare.entity.User;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    default Optional<User> findByUsernameWithRoles(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return findByNormalizedUsernameWithRoles(username.trim().toLowerCase(Locale.ROOT));
    }

    @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE LOWER(u.username) = :username AND u.deletedAt IS NULL")
    Optional<User> findByNormalizedUsernameWithRoles(@Param("username") String username);

    default Optional<User> findByEmailWithRoles(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return findByNormalizedEmailWithRoles(email.trim().toLowerCase(Locale.ROOT));
    }

    @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE LOWER(u.email) = :email AND u.deletedAt IS NULL")
    Optional<User> findByNormalizedEmailWithRoles(@Param("email") String email);

    @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE u.phone = :phone AND u.deletedAt IS NULL")
    Optional<User> findByPhoneWithRoles(@Param("phone") String phone);

    @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE u.id = :id AND u.deletedAt IS NULL")
    Optional<User> findByIdWithRoles(@Param("id") Long id);

    boolean existsByUsernameAndDeletedAtIsNull(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailAndDeletedAtIsNull(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPhoneAndDeletedAtIsNull(String phone);

    default Page<User> searchUsers(String keyword,
                                   UserStatus status,
                                   RoleCode roleCode,
                                   Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchUsersByPattern(hasKeyword, pattern, status, roleCode, pageable);
    }

    @Query("""
            SELECT DISTINCT u FROM User u
            LEFT JOIN u.userRoles ur
            LEFT JOIN ur.role r
            WHERE u.deletedAt IS NULL
              AND (:hasKeyword = false OR LOWER(u.username) LIKE :pattern
                   OR LOWER(u.fullName) LIKE :pattern
                   OR LOWER(COALESCE(u.email, '')) LIKE :pattern)
              AND (:status IS NULL OR u.status = :status)
              AND (:roleCode IS NULL OR r.code = :roleCode)
            """)
    Page<User> searchUsersByPattern(@Param("hasKeyword") boolean hasKeyword,
                                    @Param("pattern") String pattern,
                                    @Param("status") UserStatus status,
                                    @Param("roleCode") RoleCode roleCode,
                                    Pageable pageable);

    @Query("SELECT DISTINCT u FROM User u JOIN u.userRoles ur JOIN ur.role r WHERE u.deletedAt IS NULL AND u.status = 'ACTIVE' AND r.code = :roleCode")
    List<User> findActiveByRole(@Param("roleCode") RoleCode roleCode);
}
