package com.buildingcare;

import com.buildingcare.service.FileStorageService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class P26CloudinaryPrivateAssetTest {

    @Test
    @DisplayName("P2.6: Protected documents uploaded to Cloudinary use type=authenticated and never store public URLs")
    void protectedCloudinaryUploadUsesAuthenticatedTypeAndPrivateRef() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(restTemplate.postForEntity(contains("/auto/upload"), any(HttpEntity.class), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of(
                        "public_id", "buildingcare-private/doc123",
                        "resource_type", "image",
                        "format", "png",
                        "secure_url", "https://res.cloudinary.com/demo/image/upload/v1/buildingcare-private/doc123.png"
                ), HttpStatus.OK));
        when(restTemplate.getForEntity(contains("/image/download?"), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>(new byte[]{1, 2, 3}, HttpStatus.OK));

        FileStorageService svc = new FileStorageService() {
            @Override
            protected RestTemplate buildRestTemplate() {
                return restTemplate;
            }
        };
        ReflectionTestUtils.setField(svc, "cloudinaryCloudName", "demo");
        ReflectionTestUtils.setField(svc, "cloudinaryApiKey", "key123");
        ReflectionTestUtils.setField(svc, "cloudinaryApiSecret", "secret456");
        ReflectionTestUtils.setField(svc, "maxSizeBytes", 10L * 1024 * 1024);
        ReflectionTestUtils.setField(svc, "privateUploadDir", "/tmp/homehub-test-private");
        ReflectionTestUtils.setField(svc, "uploadDir", "/tmp/homehub-test-public");

        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile file = new MockMultipartFile("file", "cccd.png", "image/png", pngBytes);

        FileStorageService.StoredProtectedFile stored = svc.storeProtectedResidencyDocument(file);
        assertFalse(stored.storedPath().startsWith("https://"),
                "Protected asset must NOT store a public Cloudinary URL: " + stored.storedPath());
        assertTrue(stored.storedPath().startsWith("cloudinary-auth://"),
                "Protected asset must store authenticated reference: " + stored.storedPath());

        var loaded = svc.loadProtectedResidencyDocument(stored.storedPath());
        assertNotNull(loaded);
        verify(restTemplate).getForEntity(contains("signature="), eq(byte[].class));
    }
}
