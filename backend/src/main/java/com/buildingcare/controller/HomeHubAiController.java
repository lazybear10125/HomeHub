package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.ai.HomeHubAiDtos;
import com.buildingcare.service.ai.HomeHubAiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai/assistant")
@RequiredArgsConstructor
public class HomeHubAiController {

    private final HomeHubAiService homeHubAiService;

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN', 'RESIDENT')")
    public ApiResponse<HomeHubAiDtos.AssistantStatusResponse> getStatus() {
        return ApiResponse.ok(homeHubAiService.getStatus());
    }

    @PostMapping("/ask")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN', 'RESIDENT')")
    public ApiResponse<HomeHubAiDtos.AssistantAskResponse> ask(
            @Valid @RequestBody HomeHubAiDtos.AssistantAskRequest request) {
        return ApiResponse.ok(homeHubAiService.askAssistant(request));
    }

    @PostMapping("/complaints/{id}/analyze")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HomeHubAiDtos.ComplaintAnalysisResponse> analyzeComplaint(@PathVariable Long id) {
        return ApiResponse.ok("Đã phân tích phản ánh bằng Gemini AI",
                homeHubAiService.analyzeComplaintForStaff(id));
    }
}
