package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.ai.AiComplaintDtos;
import com.buildingcare.dto.complaint.ComplaintDtos;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ai.AiComplaintAssistantService;
import com.buildingcare.service.ai.AiComplaintSubmissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai/complaints")
@PreAuthorize("hasRole('RESIDENT')")
@RequiredArgsConstructor
public class AiComplaintController {

    private final AiComplaintAssistantService aiComplaintAssistantService;
    private final AiComplaintSubmissionService aiComplaintSubmissionService;

    @GetMapping("/status")
    public ApiResponse<AiComplaintDtos.StatusResponse> getStatus() {
        return ApiResponse.ok(aiComplaintAssistantService.getStatus());
    }

    @PostMapping("/chat")
    public ApiResponse<AiComplaintDtos.ChatResponse> chat(
            @Valid @RequestBody AiComplaintDtos.ChatRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        return ApiResponse.ok(aiComplaintAssistantService.analyzeMessage(userId, request));
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ComplaintDtos.ComplaintResponse> confirm(
            @Valid @RequestBody AiComplaintDtos.ConfirmAiComplaintRequest request) {
        return ApiResponse.ok("Gửi phản ánh thành công", aiComplaintSubmissionService.confirmAndCreate(request));
    }
}
