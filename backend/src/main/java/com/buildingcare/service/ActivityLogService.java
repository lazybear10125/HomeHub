package com.buildingcare.service;

import com.buildingcare.dto.user.UserDtos;
import com.buildingcare.entity.ActivityLog;
import com.buildingcare.entity.User;
import com.buildingcare.repository.ActivityLogRepository;
import com.buildingcare.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
                .username(username)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .details(details)
                .build();
        activityLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<UserDtos.ActivityLogResponse> search(String keyword, String entityType, Pageable pageable) {
        return activityLogRepository.searchLogs(emptyToNull(keyword), emptyToNull(entityType), pageable)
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

    private String emptyToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}
