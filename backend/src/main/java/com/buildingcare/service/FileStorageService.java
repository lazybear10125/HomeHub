package com.buildingcare.service;

import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.lang.Nullable;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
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

    private static final Set<String> ALLOWED_CONTRACT_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "application/pdf"
    );

    private static final Set<String> ALLOWED_CONTRACT_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".pdf"
    );

    private static final Set<String> ALLOWED_CHAT_IMAGE_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp"
    );

    private static final Set<String> ALLOWED_CHAT_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp",
            ".pdf", ".txt", ".csv",
            ".doc", ".docx", ".xls", ".xlsx"
    );

    private static final Set<String> ALLOWED_CHAT_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp",
            "application/pdf", "text/plain", "text/csv", "application/csv",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/octet-stream"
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

    private final Environment environment;
    private final SettingService settingService;

    public FileStorageService() {
        this(null, null);
    }

    @Autowired
    public FileStorageService(@Nullable Environment environment, @Nullable SettingService settingService) {
        this.environment = environment;
        this.settingService = settingService;
    }

    private long resolveMaxUploadBytes() {
        if (settingService != null) {
            try {
                int mb = Integer.parseInt(settingService.getValue("MAX_UPLOAD_SIZE_MB", "").trim());
                if (mb > 0) {
                    return mb * 1024L * 1024L;
                }
            } catch (RuntimeException ignored) {
            }
        }
        return maxSizeBytes;
    }

    @PostConstruct
    public void warnIfEphemeralInProduction() {
        if (isProductionProfile() && !isCloudinaryConfigured()) {
            log.warn("Production profile is active without Cloudinary credentials (CLOUDINARY_CLOUD_NAME/API_KEY/API_SECRET). "
                    + "Uploaded images and residency documents will be stored on local disk and lost on container restart.");
        }
    }

    private boolean isProductionProfile() {
        if (environment == null) {
            return false;
        }
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> "prod".equalsIgnoreCase(p)
                        || "production".equalsIgnoreCase(p)
                        || "render".equalsIgnoreCase(p));
    }

    public StoredFile storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Tệp tải lên không được để trống");
        }
        long effectiveLimit = resolveMaxUploadBytes();
        if (file.getSize() > effectiveLimit) {
            throw new BusinessException("Dung lượng tệp vượt quá " + (effectiveLimit / (1024 * 1024)) + "MB");
        }

        String originalName = file.getOriginalFilename() != null
                ? Paths.get(file.getOriginalFilename()).getFileName().toString()
                : "image.jpg";
        String ext = extractExtension(originalName);
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

        if (!ALLOWED_EXTENSIONS.contains(ext) || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new BusinessException("Chỉ chấp nhận tệp hình ảnh định dạng JPG, JPEG, PNG hoặc WEBP");
        }

        byte[] bytes = readBytesSafely(file, "Không thể đọc tệp tải lên");
        validateMagicBytes(bytes, ext, false);

        if (isCloudinaryConfigured()) {
            String cloudinaryUrl = uploadToCloudinary(bytes, originalName, "buildingcare");
            if (cloudinaryUrl != null) {
                return new StoredFile(cloudinaryUrl, originalName, contentType, file.getSize());
            }
        }

        return storeLocally(bytes, originalName, ext, contentType, file.getSize());
    }

    public StoredProtectedFile storeProtectedResidencyDocument(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Tài liệu tải lên không được để trống");
        }
        long effectiveLimit = resolveMaxUploadBytes();
        if (file.getSize() > effectiveLimit) {
            throw new BusinessException("Dung lượng tài liệu vượt quá " + (effectiveLimit / (1024 * 1024)) + "MB");
        }

        String originalName = file.getOriginalFilename() != null
                ? Paths.get(file.getOriginalFilename()).getFileName().toString()
                : "document.pdf";
        String ext = extractExtension(originalName);
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

        if (!ALLOWED_DOCUMENT_EXTENSIONS.contains(ext) || !ALLOWED_DOCUMENT_CONTENT_TYPES.contains(contentType)) {
            throw new BusinessException("Chỉ chấp nhận tài liệu định dạng PDF, JPG, JPEG, PNG hoặc WEBP");
        }

        byte[] bytes = readBytesSafely(file, "Không thể đọc tài liệu xác minh");
        validateMagicBytes(bytes, ext, true);

        StoredProtectedFile cloudinaryStored = uploadProtectedToCloudinary(
                bytes, originalName, contentType, file.getSize(), "buildingcare-private");
        if (cloudinaryStored != null) {
            return cloudinaryStored;
        }

        try {
            Path root = Paths.get(privateUploadDir).resolve("residency").toAbsolutePath().normalize();
            Files.createDirectories(root);
            String storedFilename = UUID.randomUUID() + ext;
            Path target = root.resolve(storedFilename).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("Đường dẫn tệp không hợp lệ");
            }
            Files.write(target, bytes);
            return new StoredProtectedFile(storedFilename, originalName, contentType, file.getSize());
        } catch (IOException ex) {
            log.error("Failed to save protected residency document", ex);
            throw new BusinessException("Không thể lưu tài liệu xác minh");
        }
    }

    public Resource loadProtectedResidencyDocument(String storedPath) {
        return loadProtectedFile(storedPath, "residency");
    }

    public StoredProtectedFile storeProtectedContractDocument(MultipartFile file) {
        return storeProtectedFile(file, "contracts", ALLOWED_CONTRACT_EXTENSIONS, ALLOWED_CONTRACT_CONTENT_TYPES,
                "Chỉ chấp nhận file hợp đồng định dạng PDF, JPG, JPEG hoặc PNG", "buildingcare-contracts");
    }

    public Resource loadProtectedContractDocument(String storedPath) {
        return loadProtectedFile(storedPath, "contracts");
    }

    /**
     * Validates and stores an image or document attachment for Floating Chat in private storage.
     */
    public StoredProtectedFile storeChatAttachment(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Tệp đính kèm không được để trống");
        }
        long effectiveLimit = resolveMaxUploadBytes();
        if (file.getSize() > effectiveLimit) {
            throw new BusinessException("Dung lượng tệp vượt quá " + (effectiveLimit / (1024 * 1024)) + "MB");
        }

        String originalName = file.getOriginalFilename() != null
                ? Paths.get(file.getOriginalFilename()).getFileName().toString()
                : "attachment";
        String ext = extractExtension(originalName);
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "application/octet-stream";

        if (!ALLOWED_CHAT_EXTENSIONS.contains(ext)
                || (!contentType.isBlank() && !ALLOWED_CHAT_CONTENT_TYPES.contains(contentType))
                || !isCompatibleChatContentType(ext, contentType)) {
            throw new BusinessException("Định dạng tệp không được hỗ trợ hoặc MIME type không khớp với phần mở rộng tệp");
        }

        byte[] bytes = readBytesSafely(file, "Không thể đọc tệp đính kèm");
        validateChatMagicBytes(bytes, ext);

        String resolvedContentType = normalizeChatContentType(ext, contentType);
        if (isCloudinaryConfigured()) {
            String cloudinaryRef = uploadToCloudinary(bytes, originalName, "buildingcare-chat", true);
            if (cloudinaryRef != null) {
                return new StoredProtectedFile(cloudinaryRef, originalName, resolvedContentType, file.getSize());
            }
            if (isProductionProfile()) {
                throw new BusinessException("Không thể lưu tệp đính kèm lên kho lưu trữ đám mây. Vui lòng thử lại.");
            }
        } else if (isProductionProfile()) {
            log.warn("Chat attachment uploaded in production/render profile without Cloudinary credentials");
        }

        try {
            Path root = Paths.get(privateUploadDir).resolve("chat").toAbsolutePath().normalize();
            Files.createDirectories(root);
            String storedFilename = UUID.randomUUID() + ext;
            Path target = root.resolve(storedFilename).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("Đường dẫn tệp không hợp lệ");
            }
            Files.write(target, bytes);
            return new StoredProtectedFile(storedFilename, originalName, resolvedContentType, file.getSize());
        } catch (IOException ex) {
            log.error("Failed to save chat attachment", ex);
            throw new BusinessException("Không thể lưu tệp đính kèm");
        }
    }

    public Resource loadChatAttachment(String storedPath) {
        return loadProtectedFile(storedPath, "chat");
    }

    public boolean isChatImageExtension(String fileName, String contentType) {
        String ext = fileName != null ? extractExtension(fileName) : "";
        return ALLOWED_CHAT_IMAGE_EXTENSIONS.contains(ext)
                || (contentType != null && contentType.toLowerCase().startsWith("image/"));
    }

    private void validateChatMagicBytes(byte[] bytes, String ext) {
        switch (ext) {
            case ".jpg", ".jpeg", ".png", ".webp", ".pdf" -> validateMagicBytes(bytes, ext, true);
            case ".docx", ".xlsx" -> {
                if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K' || bytes[2] != 0x03 || bytes[3] != 0x04) {
                    throw new BusinessException("Nội dung tệp không khớp với định dạng " + ext);
                }
            }
            case ".doc", ".xls" -> {
                if (bytes.length < 4
                        || (bytes[0] & 0xFF) != 0xD0
                        || (bytes[1] & 0xFF) != 0xCF
                        || (bytes[2] & 0xFF) != 0x11
                        || (bytes[3] & 0xFF) != 0xE0) {
                    throw new BusinessException("Nội dung tệp không khớp với định dạng " + ext);
                }
            }
            case ".txt", ".csv" -> {
                for (int i = 0; i < Math.min(bytes.length, 512); i++) {
                    if (bytes[i] == 0) {
                        throw new BusinessException("Tệp văn bản không hợp lệ (" + ext + ")");
                    }
                }
            }
            default -> throw new BusinessException("Định dạng tệp không được hỗ trợ (" + ext + ")");
        }
    }

    private boolean isCompatibleChatContentType(String ext, String contentType) {
        if (contentType == null || contentType.isBlank() || "application/octet-stream".equals(contentType)) {
            return true;
        }
        return switch (ext) {
            case ".jpg", ".jpeg" -> "image/jpeg".equals(contentType) || "image/jpg".equals(contentType);
            case ".png" -> "image/png".equals(contentType);
            case ".webp" -> "image/webp".equals(contentType);
            case ".pdf" -> "application/pdf".equals(contentType);
            case ".txt" -> contentType.startsWith("text/plain");
            case ".csv" -> contentType.startsWith("text/csv") || "application/csv".equals(contentType) || contentType.startsWith("text/plain");
            case ".doc" -> "application/msword".equals(contentType);
            case ".docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(contentType);
            case ".xls" -> "application/vnd.ms-excel".equals(contentType);
            case ".xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet".equals(contentType);
            default -> false;
        };
    }

    private String normalizeChatContentType(String ext, String contentType) {
        if (!"application/octet-stream".equals(contentType) && !contentType.isBlank()) {
            return contentType;
        }
        return switch (ext) {
            case ".jpg", ".jpeg" -> "image/jpeg";
            case ".png" -> "image/png";
            case ".webp" -> "image/webp";
            case ".pdf" -> "application/pdf";
            case ".txt" -> "text/plain; charset=utf-8";
            case ".csv" -> "text/csv; charset=utf-8";
            case ".doc" -> "application/msword";
            case ".docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case ".xls" -> "application/vnd.ms-excel";
            case ".xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            default -> "application/octet-stream";
        };
    }

    private StoredProtectedFile storeProtectedFile(MultipartFile file,
                                                     String subFolder,
                                                     Set<String> allowedExts,
                                                     Set<String> allowedTypes,
                                                     String formatErrorMsg,
                                                     String cloudinaryFolder) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Tệp tải lên không được để trống");
        }
        long effectiveLimit = resolveMaxUploadBytes();
        if (file.getSize() > effectiveLimit) {
            throw new BusinessException("Dung lượng tệp vượt quá " + (effectiveLimit / (1024 * 1024)) + "MB");
        }

        String originalName = file.getOriginalFilename() != null
                ? Paths.get(file.getOriginalFilename()).getFileName().toString()
                : "document.pdf";
        String ext = extractExtension(originalName);
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

        if (!allowedExts.contains(ext) || !allowedTypes.contains(contentType)) {
            throw new BusinessException(formatErrorMsg);
        }

        byte[] bytes = readBytesSafely(file, "Không thể đọc tệp tài liệu");
        validateMagicBytes(bytes, ext, true);

        StoredProtectedFile cloudinaryStored = uploadProtectedToCloudinary(
                bytes, originalName, contentType, file.getSize(), cloudinaryFolder);
        if (cloudinaryStored != null) {
            return cloudinaryStored;
        }

        try {
            Path root = Paths.get(privateUploadDir).resolve(subFolder).toAbsolutePath().normalize();
            Files.createDirectories(root);
            String storedFilename = UUID.randomUUID() + ext;
            Path target = root.resolve(storedFilename).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("Đường dẫn tệp không hợp lệ");
            }
            Files.write(target, bytes);
            return new StoredProtectedFile(storedFilename, originalName, contentType, file.getSize());
        } catch (IOException ex) {
            log.error("Failed to save protected file in {}", subFolder, ex);
            throw new BusinessException("Không thể lưu tài liệu bảo mật");
        }
    }

    private Resource loadProtectedFile(String storedPath, String subFolder) {
        if (storedPath == null || storedPath.isBlank()) {
            throw new ResourceNotFoundException("Không tìm thấy tài liệu");
        }
        String trimmed = storedPath.trim();
        if (trimmed.startsWith("cloudinary-auth://")) {
            String signedUrl = buildCloudinaryAuthenticatedDownloadUrl(trimmed);
            return fetchRemoteProtectedResource(signedUrl);
        }
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            return fetchRemoteProtectedResource(trimmed);
        }
        Path root = Paths.get(privateUploadDir).resolve(subFolder).toAbsolutePath().normalize();
        Path target = root.resolve(trimmed).normalize();
        if (!target.startsWith(root) || !Files.exists(target) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("Tệp tài liệu không tồn tại hoặc đã bị xóa");
        }
        return new FileSystemResource(target);
    }

    private StoredFile storeLocally(byte[] bytes, String originalName, String ext, String contentType, long size) {
        try {
            Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(root);
            String storedFilename = UUID.randomUUID() + ext;
            Path target = root.resolve(storedFilename).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("Đường dẫn tệp không hợp lệ");
            }
            Files.write(target, bytes);
            return new StoredFile("/uploads/" + storedFilename, originalName, contentType, size);
        } catch (IOException ex) {
            log.error("Failed to save uploaded file locally", ex);
            throw new BusinessException("Không thể lưu tệp tải lên");
        }
    }

    private byte[] readBytesSafely(MultipartFile file, String errorMessage) {
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length == 0) {
                throw new BusinessException("Tệp tải lên không được để trống");
            }
            return bytes;
        } catch (IOException ex) {
            throw new BusinessException(errorMessage);
        }
    }

    private void validateMagicBytes(byte[] bytes, String ext, boolean allowPdf) {
        boolean matches = switch (ext) {
            case ".jpg", ".jpeg" -> bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;
            case ".png" -> bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 0x50
                    && bytes[2] == 0x4E
                    && bytes[3] == 0x47
                    && bytes[4] == 0x0D
                    && bytes[5] == 0x0A
                    && bytes[6] == 0x1A
                    && bytes[7] == 0x0A;
            case ".webp" -> bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            case ".pdf" -> allowPdf
                    && bytes.length >= 5
                    && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
            default -> false;
        };
        if (!matches) {
            throw new BusinessException("Nội dung tệp không khớp với định dạng khai báo (" + ext + ")");
        }
    }

    private StoredProtectedFile uploadProtectedToCloudinary(byte[] bytes,
                                                              String originalName,
                                                              String contentType,
                                                              long size,
                                                              String cloudinaryFolder) {
        if (!isCloudinaryConfigured()) {
            return null;
        }
        String cloudinaryRef = uploadToCloudinary(bytes, originalName, cloudinaryFolder, true);
        if (cloudinaryRef != null) {
            return new StoredProtectedFile(cloudinaryRef, originalName, contentType, size);
        }
        if (isProductionProfile()) {
            throw new BusinessException("Không thể tải tài liệu lên Cloudinary. Vui lòng thử lại sau.");
        }
        return null;
    }

    private boolean isProductionProfile() {
        if (environment == null) {
            return false;
        }
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> "prod".equalsIgnoreCase(p)
                        || "production".equalsIgnoreCase(p)
                        || "render".equalsIgnoreCase(p));
    }

    public boolean isCloudinaryConfigured() {
        return cloudinaryCloudName != null && !cloudinaryCloudName.isBlank()
                && cloudinaryApiKey != null && !cloudinaryApiKey.isBlank()
                && cloudinaryApiSecret != null && !cloudinaryApiSecret.isBlank();
    }

    protected RestTemplate buildRestTemplate() {
        return new RestTemplate();
    }

    @SuppressWarnings("unchecked")
    private Resource fetchRemoteProtectedResource(String url) {
        try {
            ResponseEntity<byte[]> response = buildRestTemplate().getForEntity(url, byte[].class);
            byte[] body = response.getBody();
            if (!response.getStatusCode().is2xxSuccessful() || body == null || body.length == 0) {
                throw new ResourceNotFoundException("Không thể tải tài liệu từ kho lưu trữ");
            }
            return new ByteArrayResource(body);
        } catch (ResourceNotFoundException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.error("Failed to load protected document from remote storage", ex);
            throw new ResourceNotFoundException("Tệp tài liệu không tồn tại hoặc tạm thời không khả dụng");
        }
    }

    private String buildCloudinaryAuthenticatedDownloadUrl(String ref) {
        if (!isCloudinaryConfigured()) {
            throw new ResourceNotFoundException("Kho lưu trữ đám mây chưa được cấu hình");
        }
        String withoutScheme = ref.substring("cloudinary-auth://".length());
        int slashIdx = withoutScheme.indexOf('/');
        if (slashIdx <= 0 || slashIdx >= withoutScheme.length() - 1) {
            throw new ResourceNotFoundException("Tham chiếu tài liệu không hợp lệ");
        }
        String resourceType = withoutScheme.substring(0, slashIdx);
        String rest = withoutScheme.substring(slashIdx + 1);
        String publicId = rest;
        String format = null;
        int queryIdx = rest.indexOf("?format=");
        if (queryIdx > 0) {
            publicId = rest.substring(0, queryIdx);
            format = rest.substring(queryIdx + "?format=".length());
        }
        long expiresAt = (System.currentTimeMillis() / 1000L) + 120L;
        try {
            StringBuilder sigPayload = new StringBuilder();
            sigPayload.append("expires_at=").append(expiresAt);
            if (format != null && !format.isBlank()) {
                sigPayload.append("&format=").append(format);
            }
            sigPayload.append("&public_id=").append(publicId);
            sigPayload.append("&type=authenticated").append(cloudinaryApiSecret);
            String signature = HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-1").digest(sigPayload.toString().getBytes(StandardCharsets.UTF_8)));

            UriComponentsBuilder builder = UriComponentsBuilder
                    .fromHttpUrl("https://api.cloudinary.com/v1_1/" + cloudinaryCloudName + "/" + resourceType + "/download")
                    .queryParam("api_key", cloudinaryApiKey)
                    .queryParam("expires_at", expiresAt);
            if (format != null && !format.isBlank()) {
                builder.queryParam("format", format);
            }
            return builder
                    .queryParam("public_id", publicId)
                    .queryParam("type", "authenticated")
                    .queryParam("signature", signature)
                    .toUriString();
        } catch (NoSuchAlgorithmException ex) {
            throw new ResourceNotFoundException("Không thể tạo chữ ký tải tài liệu");
        }
    }

    private String uploadToCloudinary(byte[] bytes, String originalName, String folder) {
        return uploadToCloudinary(bytes, originalName, folder, false);
    }

    private String uploadToCloudinary(byte[] bytes, String originalName, String folder, boolean authenticated) {
        try {
            long timestamp = System.currentTimeMillis() / 1000L;
            String signaturePayload = authenticated
                    ? "folder=" + folder + "&timestamp=" + timestamp + "&type=authenticated" + cloudinaryApiSecret
                    : "folder=" + folder + "&timestamp=" + timestamp + cloudinaryApiSecret;
            String signature = HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-1").digest(signaturePayload.getBytes(StandardCharsets.UTF_8)));

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    return originalName;
                }
            });
            body.add("api_key", cloudinaryApiKey);
            body.add("timestamp", String.valueOf(timestamp));
            body.add("folder", folder);
            if (authenticated) {
                body.add("type", "authenticated");
            }
            body.add("signature", signature);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            ResponseEntity<Map> resp = buildRestTemplate().postForEntity(
                    "https://api.cloudinary.com/v1_1/" + cloudinaryCloudName + "/auto/upload",
                    new HttpEntity<>(body, headers),
                    Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                if (authenticated) {
                    Object publicIdObj = resp.getBody().get("public_id");
                    if (publicIdObj != null) {
                        String resourceType = resp.getBody().get("resource_type") != null
                                ? resp.getBody().get("resource_type").toString()
                                : "image";
                        Object formatObj = resp.getBody().get("format");
                        String ref = "cloudinary-auth://" + resourceType + "/" + publicIdObj;
                        if (formatObj != null && !formatObj.toString().isBlank()) {
                            ref += "?format=" + formatObj;
                        }
                        return ref;
                    }
                } else {
                    Object secureUrl = resp.getBody().get("secure_url");
                    if (secureUrl != null) {
                        return secureUrl.toString();
                    }
                }
            }
        } catch (NoSuchAlgorithmException | RuntimeException ex) {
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

    /**
     * Writes an idempotent demo image into public upload dir (dev/demo seeding only).
     */
    public String ensurePublicDemoImage(String fileName, byte[] bytes) {
        try {
            Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(root);
            Path target = root.resolve(fileName).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("Đường dẫn tệp minh họa không hợp lệ");
            }
            if (!Files.exists(target)) {
                Files.write(target, bytes);
            }
            return "/uploads/" + fileName;
        } catch (IOException ex) {
            log.warn("Could not write demo public image {}: {}", fileName, ex.getMessage());
            return "/uploads/" + fileName;
        }
    }

    /**
     * Writes an idempotent demo file into protected upload subFolder (dev/demo seeding only).
     */
    public String ensurePrivateDemoFile(String subFolder, String fileName, byte[] bytes) {
        try {
            Path root = Paths.get(privateUploadDir).resolve(subFolder).toAbsolutePath().normalize();
            Files.createDirectories(root);
            Path target = root.resolve(fileName).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("Đường dẫn tệp bảo mật minh họa không hợp lệ");
            }
            if (!Files.exists(target)) {
                Files.write(target, bytes);
            }
            return fileName;
        } catch (IOException ex) {
            log.warn("Could not write demo private file {}/{}: {}", subFolder, fileName, ex.getMessage());
            return fileName;
        }
    }

    public record StoredFile(String url, String fileName, String contentType, long size) {}

    public record StoredProtectedFile(String storedPath, String fileName, String contentType, long size) {}
}
