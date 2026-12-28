package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.UnauthorizedException;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ScheduledOperationsCoordinator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequestMapping("/api/internal/jobs")
@RequiredArgsConstructor
public class InternalJobsController {

    private final ScheduledOperationsCoordinator coordinator;

    @Value("${app.jobs.internal-secret:}")
    private String internalSecret;

    @PostMapping("/run")
    public ApiResponse<Map<String, Object>> runDailyJobs(
            @RequestHeader(value = "X-Job-Secret", required = false) String headerSecret,
            @RequestParam(defaultValue = "false") boolean force) {
        boolean validSecret = internalSecret != null && !internalSecret.isBlank()
                && headerSecret != null && !headerSecret.isBlank()
                && MessageDigest.isEqual(
                        internalSecret.getBytes(StandardCharsets.UTF_8),
                        headerSecret.getBytes(StandardCharsets.UTF_8));
        if (!validSecret && !isAdminAuthenticated()) {
            throw new UnauthorizedException("Không có quyền kích hoạt tác vụ định kỳ");
        }
        return ApiResponse.ok("Đã xử lý tác vụ định kỳ", coordinator.runDailyOperationsIfDue(force));
    }

    private boolean isAdminAuthenticated() {
        try {
            return SecurityUtils.hasRole(RoleCode.ADMIN);
        } catch (UnauthorizedException ex) {
            return false;
        }
    }
}
