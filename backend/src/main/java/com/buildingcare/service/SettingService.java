package com.buildingcare.service;

import com.buildingcare.dto.notification.NotificationDtos;
import com.buildingcare.entity.SystemSetting;
import com.buildingcare.entity.User;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.SystemSettingRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SettingService {

    private final SystemSettingRepository settingRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    @Transactional(readOnly = true)
    public List<NotificationDtos.SystemSettingDto> getAllSettings() {
        return settingRepository.findAll().stream()
                .map(s -> NotificationDtos.SystemSettingDto.builder()
                        .settingKey(s.getSettingKey())
                        .settingValue(s.getSettingValue())
                        .description(s.getDescription())
                        .updatedAt(s.getUpdatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public String getValue(String key, String defaultValue) {
        return settingRepository.findBySettingKey(key)
                .map(SystemSetting::getSettingValue)
                .orElse(defaultValue);
    }

    @Transactional
    public NotificationDtos.SystemSettingDto updateSetting(String key, String value) {
        SystemSetting setting = settingRepository.findBySettingKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cấu hình: " + key));
        User currentUser = userRepository.findById(SecurityUtils.getCurrentUserId()).orElse(null);
        setting.setSettingValue(value.trim());
        setting.setUpdatedBy(currentUser);
        setting = settingRepository.save(setting);

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "UPDATE_SETTING", "SYSTEM_SETTING", setting.getId(), key + " = " + value);

        return NotificationDtos.SystemSettingDto.builder()
                .settingKey(setting.getSettingKey())
                .settingValue(setting.getSettingValue())
                .description(setting.getDescription())
                .updatedAt(setting.getUpdatedAt())
                .build();
    }
}
