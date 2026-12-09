package com.buildingcare.service;

import com.buildingcare.dto.user.UserDtos;
import com.buildingcare.entity.ActivityLog;
import com.buildingcare.entity.User;
import com.buildingcare.repository.ActivityLogRepository;
import com.buildingcare.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;
    private final UserRepository userRepository;

    @Transactional
    public void log(Long userId, String username, String action, String entityType, Long entityId, String details) {
        User user = userId != null ? userRepository.findById(userId).orElse(null) : null;
        ActivityLog entry = ActivityLog.builder()
                .user(user)
                .username(truncate(username, 60))
                .action(truncate(action, 80))
                .entityType(truncate(entityType, 60))
                .entityId(entityId)
                .details(truncate(details, 1000))
                .ipAddress(resolveClientIp())
                .build();
        activityLogRepository.save(entry);
    }

    private String truncate(String val, int maxLen) {
        if (val == null || val.length() <= maxLen) {
            return val;
        }
        return val.substring(0, maxLen);
    }

    @Transactional(readOnly = true)
    public Page<UserDtos.ActivityLogResponse> search(String keyword, String entityType, LocalDate from, LocalDate to, Pageable pageable) {
        return activityLogRepository.searchLogs(emptyToNull(keyword), emptyToNull(entityType), from, to, pageable)
                .map(al -> UserDtos.ActivityLogResponse.builder()
                        .id(al.getId())
                        .userId(al.getUser() != null ? al.getUser().getId() : null)
                        .username(al.getUsername())
                        .action(al.getAction())
                        .entityType(al.getEntityType())
                        .entityId(al.getEntityId())
                        .details(al.getDetails())
                        .ipAddress(al.getIpAddress())
                        .createdAt(al.getCreatedAt())
                        .build());
    }

    @Transactional(readOnly = true)
    public Page<UserDtos.ActivityLogResponse> search(String keyword, String entityType, Pageable pageable) {
        return search(keyword, entityType, null, null, pageable);
    }

    private String resolveClientIp() {
        try {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                HttpServletRequest req = attrs.getRequest();
                String forwarded = req.getHeader("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                    String first = forwarded.split(",")[0].trim();
                    return first.length() <= 60 ? first : first.substring(0, 60);
                }
                String remote = req.getRemoteAddr();
                if (remote != null && !remote.isBlank()) {
                    return remote.length() <= 60 ? remote : remote.substring(0, 60);
                }
            }
        } catch (RuntimeException ignored) {
        }
        return null;
    }

    private String emptyToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}
