package com.buildingcare.repository;

import com.buildingcare.entity.BuildingDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BuildingDocumentRepository extends JpaRepository<BuildingDocument, Long> {
    @Query("SELECT d FROM BuildingDocument d LEFT JOIN FETCH d.uploadedBy u WHERE (:onlyPublished = false OR d.published = true) AND (:category IS NULL OR d.category = :category) ORDER BY d.createdAt DESC")
    List<BuildingDocument> findDocuments(@Param("onlyPublished") boolean onlyPublished, @Param("category") String category);

    List<BuildingDocument> findByPublishedTrueOrderByCreatedAtDesc();
}
