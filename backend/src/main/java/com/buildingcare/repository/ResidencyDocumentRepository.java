package com.buildingcare.repository;

import com.buildingcare.entity.ResidencyDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ResidencyDocumentRepository extends JpaRepository<ResidencyDocument, Long> {
    List<ResidencyDocument> findByRequestIdOrderByUploadedAtAsc(Long requestId);

    List<ResidencyDocument> findByRequestIdInOrderByUploadedAtAsc(List<Long> requestIds);

    @Query("""
            SELECT d FROM ResidencyDocument d
            JOIN FETCH d.request rr
            JOIN FETCH rr.resident r
            WHERE d.id = :id
            """)
    Optional<ResidencyDocument> findByIdWithRequest(@Param("id") Long id);
}
