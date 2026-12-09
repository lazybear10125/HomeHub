package com.buildingcare.service;

import com.buildingcare.entity.BuildingDocument;
import com.buildingcare.entity.User;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.BuildingDocumentRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.security.SecurityUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BuildingDocumentService {

    private final BuildingDocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final ActivityLogService activityLogService;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentDto {
        private Long id;
        private String title;
        private String category;
        private String description;
        private String contentSummary;
        private String fileName;
        private String contentType;
        private long fileSize;
        private boolean published;
        private String uploadedByName;
        private LocalDateTime createdAt;
    }

    public record DocumentDownload(Resource resource, String fileName, String contentType) {}

    @Transactional(readOnly = true)
    public List<DocumentDto> listDocuments(String category) {
        boolean isStaff = SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
        String normalizedCat = (category == null || category.isBlank()) ? null : category.trim().toUpperCase();
        return documentRepository.findDocuments(!isStaff, normalizedCat).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BuildingDocument> listPublishedDocuments() {
        return documentRepository.findByPublishedTrueOrderByCreatedAtDesc();
    }

    @Transactional
    public DocumentDto uploadDocument(String title, String category, String description,
                                      String contentSummary, boolean published, MultipartFile file) {
        User uploader = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        FileStorageService.StoredProtectedFile stored = fileStorageService.storeProtectedResidencyDocument(file);

        BuildingDocument doc = BuildingDocument.builder()
                .title(title.trim())
                .category(category != null && !category.isBlank() ? category.trim().toUpperCase() : "REGULATION")
                .description(description != null ? description.trim() : null)
                .contentSummary(contentSummary != null ? contentSummary.trim() : null)
                .fileName(stored.fileName())
                .storedPath(stored.storedPath())
                .contentType(stored.contentType())
                .fileSize(stored.size())
                .published(published)
                .uploadedBy(uploader)
                .build();
        doc = documentRepository.save(doc);

        activityLogService.log(uploader.getId(), uploader.getUsername(), "UPLOAD_BUILDING_DOCUMENT",
                "BUILDING_DOCUMENT", doc.getId(), "Tải lên tài liệu: " + doc.getTitle());
        return toDto(doc);
    }

    @Transactional(readOnly = true)
    public DocumentDownload downloadDocument(Long id) {
        BuildingDocument doc = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài liệu tòa nhà"));
        if (!doc.isPublished() && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER)) {
            throw new ForbiddenException("Bạn không có quyền truy cập tài liệu nội bộ này");
        }
        Resource resource = fileStorageService.loadProtectedResidencyDocument(doc.getStoredPath());
        return new DocumentDownload(resource, doc.getFileName(), doc.getContentType());
    }

    @Transactional
    public void deleteDocument(Long id) {
        BuildingDocument doc = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài liệu tòa nhà"));
        documentRepository.delete(doc);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "DELETE_BUILDING_DOCUMENT", "BUILDING_DOCUMENT", id, "Xóa tài liệu: " + doc.getTitle());
    }

    private DocumentDto toDto(BuildingDocument d) {
        return DocumentDto.builder()
                .id(d.getId())
                .title(d.getTitle())
                .category(d.getCategory())
                .description(d.getDescription())
                .contentSummary(d.getContentSummary())
                .fileName(d.getFileName())
                .contentType(d.getContentType())
                .fileSize(d.getFileSize())
                .published(d.isPublished())
                .uploadedByName(d.getUploadedBy() != null ? d.getUploadedBy().getFullName() : null)
                .createdAt(d.getCreatedAt())
                .build();
    }
}
