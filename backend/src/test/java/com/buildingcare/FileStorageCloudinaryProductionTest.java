package com.buildingcare;

import com.buildingcare.exception.BusinessException;
import com.buildingcare.service.FileStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FileStorageCloudinaryProductionTest {

    @TempDir
    Path tempDir;

    private FileStorageService createService(String activeProfile) {
        MockEnvironment env = new MockEnvironment();
        if (activeProfile != null) {
            env.setActiveProfiles(activeProfile);
        }
        RestTemplate failingRestTemplate = mock(RestTemplate.class);
        when(failingRestTemplate.postForEntity(anyString(), any(), any(Class.class)))
                .thenThrow(new RestClientException("Simulated Cloudinary outage"));

        FileStorageService service = new FileStorageService(env, null) {
            @Override
            protected RestTemplate buildRestTemplate() {
                return failingRestTemplate;
            }
        };
        ReflectionTestUtils.setField(service, "privateUploadDir", tempDir.toString());
        ReflectionTestUtils.setField(service, "maxSizeBytes", 5L * 1024 * 1024);
        ReflectionTestUtils.setField(service, "cloudinaryCloudName", "demo-cloud");
        ReflectionTestUtils.setField(service, "cloudinaryApiKey", "demo-key");
        ReflectionTestUtils.setField(service, "cloudinaryApiSecret", "demo-secret");
        return service;
    }

    private MockMultipartFile validPdf(String name) {
        byte[] pdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF".getBytes();
        return new MockMultipartFile("file", name, "application/pdf", pdfBytes);
    }

    @Test
    void productionThrowsErrorInsteadOfFallingBackToLocalWhenCloudinaryFailsForContractAndResidencyDocs() throws Exception {
        FileStorageService service = createService("prod");

        assertThatThrownBy(() -> service.storeProtectedContractDocument(validPdf("contract.pdf")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Cloudinary");

        assertThatThrownBy(() -> service.storeProtectedResidencyDocument(validPdf("residency.pdf")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Cloudinary");

        try (var stream = Files.walk(tempDir)) {
            long regularFiles = stream.filter(Files::isRegularFile).count();
            assertThat(regularFiles).isZero();
        }
    }

    @Test
    void nonProductionStillFallsBackToLocalWhenCloudinaryFails() {
        FileStorageService service = createService("dev");

        FileStorageService.StoredProtectedFile stored = service.storeProtectedContractDocument(validPdf("contract.pdf"));
        assertThat(stored.storedPath()).endsWith(".pdf");
        assertThat(Files.exists(tempDir.resolve("contracts").resolve(stored.storedPath()))).isTrue();
    }
}
