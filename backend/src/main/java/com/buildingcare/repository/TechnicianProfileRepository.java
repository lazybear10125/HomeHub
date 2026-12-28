package com.buildingcare.repository;

import com.buildingcare.entity.TechnicianProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface TechnicianProfileRepository extends JpaRepository<TechnicianProfile, Long> {
    Optional<TechnicianProfile> findByUserId(Long userId);
    boolean existsByEmployeeCode(String employeeCode);

    @Query("""
            SELECT tp FROM TechnicianProfile tp
            JOIN FETCH tp.user u
            LEFT JOIN FETCH tp.team t
            WHERE u.deletedAt IS NULL
            ORDER BY tp.employeeCode ASC
            """)
    List<TechnicianProfile> findAllWithUserAndTeam();
}
