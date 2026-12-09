package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.service.BuildingDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class BuildingDocumentController {

    private final BuildingDocumentService documentService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<BuildingDocumentService.DocumentDto>> listDocuments(
            @RequestParam(required = false) String category) {
        return ApiResponse.ok(documentService.listDocuments(category));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDocumentService.DocumentDto> uploadDocument(
            @RequestParam("title") String title,
            @RequestParam(value = "category", defaultValue = "REGULATION") String category,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "contentSummary", required = false) String contentSummary,
            @RequestParam(value = "published", defaultValue = "true") boolean published,
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok("Tải lên tài liệu tòa nhà thành công",
                documentService.uploadDocument(title, category, description, contentSummary, published, file));
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long id) {
        BuildingDocumentService.DocumentDownload dl = documentService.downloadDocument(id);
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (dl.contentType() != null && !dl.contentType().isBlank()) {
            try {
                mediaType = MediaType.parseMediaType(dl.contentType());
            } catch (InvalidMediaTypeException ignored) {
            }
        }
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(dl.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(dl.resource());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Void> deleteDocument(@PathVariable Long id) {
        documentService.deleteDocument(id);
        return ApiResponse.ok("Đã xóa tài liệu tòa nhà", null);
    }
}
