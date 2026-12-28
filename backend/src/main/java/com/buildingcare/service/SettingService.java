package com.buildingcare.service;

import com.buildingcare.dto.notification.NotificationDtos;
import com.buildingcare.entity.SystemSetting;
import com.buildingcare.entity.User;
import com.buildingcare.exception.BusinessException;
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
                .filter(v -> v != null)
                .orElse(defaultValue);
    }

    @Transactional
    public void upsertInternal(String key, String value, String description) {
        SystemSetting setting = settingRepository.findBySettingKey(key)
                .orElseGet(() -> SystemSetting.builder()
                        .settingKey(key)
                        .description(description)
                        .build());
        setting.setSettingValue(value);
        if (description != null && (setting.getDescription() == null || setting.getDescription().isBlank())) {
            setting.setDescription(description);
        }
        settingRepository.save(setting);
    }

    @Transactional
    public NotificationDtos.SystemSettingDto updateSetting(String key, String value) {
        SystemSetting setting = settingRepository.findBySettingKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cấu hình: " + key));
        String trimmed = value != null ? value.trim() : "";
        if (trimmed.isEmpty() || trimmed.length() > 500) {
            throw new BusinessException("Giá trị cấu hình phải từ 1 đến 500 ký tự");
        }
        validateSettingValue(key, trimmed);

        User currentUser = userRepository.findById(SecurityUtils.getCurrentUserId()).orElse(null);
        setting.setSettingValue(trimmed);
        setting.setUpdatedBy(currentUser);
        setting = settingRepository.save(setting);

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "UPDATE_SETTING", "SYSTEM_SETTING", setting.getId(), key + " = " + trimmed);

        return NotificationDtos.SystemSettingDto.builder()
                .settingKey(setting.getSettingKey())
                .settingValue(setting.getSettingValue())
                .description(setting.getDescription())
                .updatedAt(setting.getUpdatedAt())
                .build();
    }

    private void validateSettingValue(String key, String val) {
        if ("INVOICE_DUE_DAYS".equals(key)) {
            int days = parsePositiveInt(val, "Số ngày hạn thanh toán phải là số nguyên từ 1 đến 365");
            if (days < 1 || days > 365) {
                throw new BusinessException("Số ngày hạn thanh toán phải từ 1 đến 365");
            }
        } else if ("MAX_UPLOAD_SIZE_MB".equals(key)) {
            int mb = parsePositiveInt(val, "Dung lượng upload tối đa phải là số nguyên từ 1 đến 50 MB");
            if (mb < 1 || mb > 50) {
                throw new BusinessException("Dung lượng upload tối đa phải từ 1 đến 50 MB");
            }
        } else if ("ALLOW_PARTIAL_PAYMENT".equals(key)) {
            if (!"true".equalsIgnoreCase(val) && !"false".equalsIgnoreCase(val)) {
                throw new BusinessException("Giá trị ALLOW_PARTIAL_PAYMENT phải là 'true' hoặc 'false'");
            }
        } else if ("CONTRACT_ALERT_DAYS".equals(key)) {
            String[] parts = val.split(",");
            if (parts.length == 0) {
                throw new BusinessException("CONTRACT_ALERT_DAYS phải là danh sách số ngày cách nhau bởi dấu phẩy (VD: 30,15,7)");
            }
            for (String p : parts) {
                int days = parsePositiveInt(p.trim(), "Mỗi mốc CONTRACT_ALERT_DAYS phải là số nguyên từ 1 đến 365");
                if (days < 1 || days > 365) {
                    throw new BusinessException("Mỗi mốc CONTRACT_ALERT_DAYS phải từ 1 đến 365 ngày");
                }
            }
        }
    }

    private int parsePositiveInt(String val, String errorMsg) {
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException ex) {
            throw new BusinessException(errorMsg);
        }
    }
}
