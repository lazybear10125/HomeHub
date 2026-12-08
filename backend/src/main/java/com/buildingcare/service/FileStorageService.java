package com.buildingcare.service;

import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp"
    );

    private static final Set<String> ALLOWED_DOCUMENT_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "application/pdf"
    );

    private static final Set<String> ALLOWED_DOCUMENT_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp", ".pdf"
    );

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Value("${app.private-upload.dir:./private-uploads}")
    private String privateUploadDir;

    @Value("${app.upload.max-size-bytes:5242880}")
    private long maxSizeBytes;

    @Value("${app.cloudinary.cloud-name:}")
    private String cloudinaryCloudName;

    @Value("${app.cloudinary.api-key:}")
    private String cloudinaryApiKey;

    @Value("${app.cloudinary.api-secret:}")
    private String cloudinaryApiSecret;

    public StoredFile storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Tệp tải lên không được để trống");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("Dung lượng tệp vượt quá 5MB");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "image.jpg";
        String ext = extractExtension(originalName);
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

        if (!ALLOWED_EXTENSIONS.contains(ext) || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new BusinessException("Chỉ chấp nhận tệp hình ảnh định dạng JPG, JPEG, PNG hoặc WEBP");
        }

        if (isCloudinaryConfigured()) {
            String cloudinaryUrl = uploadToCloudinary(file, originalName);
            if (cloudinaryUrl != null) {
                return new StoredFile(cloudinaryUrl, originalName, contentType, file.getSize());
            }
        }

        return storeLocally(file, originalName, ext, contentType);
    }

    public StoredProtectedFile storeProtectedResidencyDocument(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Tài liệu tải lên không được để trống");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("Dung lượng tài liệu vượt quá 5MB");
        }

        String originalName = file.getOriginalFilename() != null
                ? Paths.get(file.getOriginalFilename()).getFileName().toString()
                : "document.pdf";
        String ext = extractExtension(originalName);
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

        if (!ALLOWED_DOCUMENT_EXTENSIONS.contains(ext) || !ALLOWED_DOCUMENT_CONTENT_TYPES.contains(contentType)) {
            throw new BusinessException("Chỉ chấp nhận tài liệu định dạng PDF, JPG, JPEG, PNG hoặc WEBP");
        }

        try {
            Path root = Paths.get(privateUploadDir).resolve("residency").toAbsolutePath().normalize();
            Files.createDirectories(root);
            String storedFilename = UUID.randomUUID() + ext;
            Path target = root.resolve(storedFilename).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("Đường dẫn tệp không hợp lệ");
            }
            Files.write(target, file.getBytes());
            return new StoredProtectedFile(storedFilename, originalName, contentType, file.getSize());
        } catch (IOException ex) {
            log.error("Failed to save protected residency document", ex);
            throw new BusinessException("Không thể lưu tài liệu xác minh");
        }
    }

    public Resource loadProtectedResidencyDocument(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            throw new ResourceNotFoundException("Không tìm thấy tài liệu");
        }
        Path root = Paths.get(privateUploadDir).resolve("residency").toAbsolutePath().normalize();
        Path target = root.resolve(storedPath).normalize();
        if (!target.startsWith(root) || !Files.exists(target) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("Tệp tài liệu không tồn tại hoặc đã bị xóa");
        }
        return new FileSystemResource(target);
    }

    private StoredFile storeLocally(MultipartFile file, String originalName, String ext, String contentType) {
        try {
            Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(root);
            String storedFilename = UUID.randomUUID() + ext;
            Path target = root.resolve(storedFilename).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("Đường dẫn tệp không hợp lệ");
            }
            Files.write(target, file.getBytes());
            return new StoredFile("/uploads/" + storedFilename, originalName, contentType, file.getSize());
        } catch (IOException ex) {
            log.error("Failed to save uploaded file locally", ex);
            throw new BusinessException("Không thể lưu tệp tải lên");
        }
    }

    private boolean isCloudinaryConfigured() {
        return cloudinaryCloudName != null && !cloudinaryCloudName.isBlank()
                && cloudinaryApiKey != null && !cloudinaryApiKey.isBlank()
                && cloudinaryApiSecret != null && !cloudinaryApiSecret.isBlank();
    }

    @SuppressWarnings("unchecked")
    private String uploadToCloudinary(MultipartFile file, String originalName) {
        try {
            long timestamp = System.currentTimeMillis() / 1000L;
            String signaturePayload = "folder=buildingcare&timestamp=" + timestamp + cloudinaryApiSecret;
            String signature = HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-1").digest(signaturePayload.getBytes(StandardCharsets.UTF_8)));

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return originalName;
                }
            });
            body.add("api_key", cloudinaryApiKey);
            body.add("timestamp", String.valueOf(timestamp));
            body.add("folder", "buildingcare");
            body.add("signature", signature);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            RestTemplate restTemplate = new RestTemplate();
            ResponseEntity<Map> resp = restTemplate.postForEntity(
                    "https://api.cloudinary.com/v1_1/" + cloudinaryCloudName + "/image/upload",
                    new HttpEntity<>(body, headers),
                    Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                Object secureUrl = resp.getBody().get("secure_url");
                if (secureUrl != null) {
                    return secureUrl.toString();
                }
            }
        } catch (IOException | NoSuchAlgorithmException | RuntimeException ex) {
            log.warn("Cloudinary upload failed, falling back to local storage: {}", ex.getMessage());
        }
        return null;
    }

    private String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0) {
            return "";
        }
        return filename.substring(idx).toLowerCase();
    }

    public record StoredFile(String url, String fileName, String contentType, long size) {}

    public record StoredProtectedFile(String storedPath, String fileName, String contentType, long size) {}
}
