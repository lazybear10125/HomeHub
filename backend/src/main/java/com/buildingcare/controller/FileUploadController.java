package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileUploadController {

    private final FileStorageService fileStorageService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<FileStorageService.StoredFile> uploadImage(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok("Tải tệp lên thành công", fileStorageService.storeImage(file));
    }
}
