package com.buildingcare.service.integrations;

import com.buildingcare.dto.integrations.GoogleSheetsDtos;
import com.buildingcare.entity.GoogleSheetsConflict;
import com.buildingcare.entity.User;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.GoogleSheetsConflictRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ActivityLogService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class GoogleSheetsConflictService {

    private final GoogleSheetsConflictRepository conflictRepository;
    private final GoogleSheetsMappingService mappingService;
    private final GoogleSheetsImportService importService;
    private final GoogleSheetsExportService exportService;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<GoogleSheetsDtos.ConflictDto> listOpenConflicts() {
        return conflictRepository.findByStatusOrderByCreatedAtDesc("OPEN").stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public GoogleSheetsConflict recordConflictIfNew(String moduleName,
                                                    Long entityId,
                                                    String stableKey,
                                                    String sheetName,
                                                    Map<String, Object> localSnapshot,
                                                    Map<String, Object> remoteSnapshot,
                                                    Long localVersion,
                                                    Long remoteVersion) {
        return conflictRepository.findFirstByStableKeyAndStatus(stableKey, "OPEN")
                .orElseGet(() -> conflictRepository.save(GoogleSheetsConflict.builder()
                        .moduleName(moduleName)
                        .entityId(entityId)
                        .stableKey(stableKey)
                        .sheetName(sheetName)
                        .localSnapshotJson(mappingService.toJson(localSnapshot))
                        .remoteSnapshotJson(mappingService.toJson(remoteSnapshot))
                        .localVersion(localVersion)
                        .remoteVersion(remoteVersion)
                        .status("OPEN")
                        .build()));
    }

    @Transactional
    public GoogleSheetsDtos.ConflictDto resolveConflict(Long conflictId, GoogleSheetsDtos.ResolveConflictRequest req) {
        GoogleSheetsConflict conflict = conflictRepository.findById(conflictId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy xung đột dữ liệu"));
        if (!"OPEN".equals(conflict.getStatus())) {
            throw new BusinessException("Xung đột này đã được xử lý trước đó");
        }
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản quản trị"));

        String resolution = req.getResolution().trim().toUpperCase();
        switch (resolution) {
            case "KEEP_HOMEHUB" -> {
                conflict.setStatus("RESOLVED_KEEP_HOMEHUB");
                exportService.exportModule(conflict.getModuleName(), "CONFLICT_RESOLVE");
            }
            case "APPLY_SHEET" -> {
                Map<String, Object> remoteValues = parseJsonMap(conflict.getRemoteSnapshotJson());
                importService.applyResolvedConflictFromSheet(conflict.getModuleName(), conflict.getEntityId(), remoteValues, actor);
                conflict.setStatus("RESOLVED_APPLY_SHEET");
            }
            case "DISMISS" -> conflict.setStatus("DISMISSED");
            default -> throw new BusinessException("Lựa chọn xử lý xung đột không hợp lệ (KEEP_HOMEHUB, APPLY_SHEET, DISMISS)");
        }

        conflict.setResolvedBy(actor);
        conflict.setResolvedAt(LocalDateTime.now());
        conflict.setResolutionNote(req.getNote());
        conflict = conflictRepository.save(conflict);

        activityLogService.log(actor.getId(), actor.getUsername(), "RESOLVE_GOOGLE_SHEETS_CONFLICT",
                "GOOGLE_SHEETS_CONFLICT", conflict.getId(),
                "Xử lý xung đột " + conflict.getStableKey() + " -> " + conflict.getStatus());

        return toDto(conflict);
    }

    private Map<String, Object> parseJsonMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private GoogleSheetsDtos.ConflictDto toDto(GoogleSheetsConflict c) {
        return GoogleSheetsDtos.ConflictDto.builder()
                .id(c.getId())
                .moduleName(c.getModuleName())
                .entityId(c.getEntityId())
                .stableKey(c.getStableKey())
                .sheetName(c.getSheetName())
                .localSnapshotJson(c.getLocalSnapshotJson())
                .remoteSnapshotJson(c.getRemoteSnapshotJson())
                .localVersion(c.getLocalVersion())
                .remoteVersion(c.getRemoteVersion())
                .status(c.getStatus())
                .resolvedByName(c.getResolvedBy() != null ? c.getResolvedBy().getFullName() : null)
                .resolvedAt(c.getResolvedAt())
                .resolutionNote(c.getResolutionNote())
                .createdAt(c.getCreatedAt())
                .build();
    }
}
