package com.buildingcare.repository;

import com.buildingcare.entity.ResidencyRelationshipLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ResidencyRelationshipLogRepository extends JpaRepository<ResidencyRelationshipLog, Long> {
    @Query("""
            SELECT l FROM ResidencyRelationshipLog l
            JOIN FETCH l.apartment a
            JOIN FETCH l.resident r
            LEFT JOIN FETCH l.actorUser u
            WHERE l.requestId = :requestId
            ORDER BY l.createdAt DESC, l.id DESC
            """)
    List<ResidencyRelationshipLog> findByRequestIdWithDetails(@Param("requestId") Long requestId);

    @Query("""
            SELECT l FROM ResidencyRelationshipLog l
            JOIN FETCH l.apartment a
            JOIN FETCH l.resident r
            LEFT JOIN FETCH l.actorUser u
            WHERE l.apartment.id = :apartmentId
            ORDER BY l.createdAt DESC, l.id DESC
            """)
    List<ResidencyRelationshipLog> findByApartmentIdWithDetails(@Param("apartmentId") Long apartmentId);

    @Query("""
            SELECT l FROM ResidencyRelationshipLog l
            JOIN FETCH l.apartment a
            JOIN FETCH l.resident r
            LEFT JOIN FETCH l.actorUser u
            WHERE l.resident.id = :residentId
            ORDER BY l.createdAt DESC, l.id DESC
            """)
    List<ResidencyRelationshipLog> findByResidentIdWithDetails(@Param("residentId") Long residentId);
}
