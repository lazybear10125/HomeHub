package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.notification.NotificationDtos;
import com.buildingcare.dto.user.UserDtos;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.service.ActivityLogService;
import com.buildingcare.service.AuthService;
import com.buildingcare.service.SettingService;
import com.buildingcare.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;
    private final ActivityLogService activityLogService;
    private final SettingService settingService;

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<PageResponse<UserDtos.UserResponse>> listUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) RoleCode role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(userService.searchUsers(keyword, status, role, pageable));
    }

    @GetMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserDtos.UserResponse> getUser(@PathVariable Long id) {
        return ApiResponse.ok(userService.getById(id));
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserDtos.UserResponse> createUser(@Valid @RequestBody UserDtos.CreateUserRequest req) {
        return ApiResponse.ok("Tạo tài khoản thành công", userService.createUser(req));
    }

    @PutMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserDtos.UserResponse> updateUser(@PathVariable Long id,
                                                         @Valid @RequestBody UserDtos.UpdateUserRequest req) {
        return ApiResponse.ok("Cập nhật tài khoản thành công", userService.updateUser(id, req));
    }

    @PatchMapping("/users/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserDtos.UserResponse> updateStatus(@PathVariable Long id,
                                                           @RequestBody UserDtos.UpdateStatusRequest req) {
        return ApiResponse.ok("Cập nhật trạng thái thành công", userService.updateStatus(id, req.getStatus()));
    }

    @PutMapping("/users/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserDtos.UserResponse> assignRoles(@PathVariable Long id,
                                                          @Valid @RequestBody UserDtos.AssignRolesRequest req) {
        return ApiResponse.ok("Cập nhật vai trò thành công", userService.assignRoles(id, req.getRoles()));
    }

    @PostMapping("/users/{id}/send-reset")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Object>> sendPasswordReset(@PathVariable Long id) {
        return ApiResponse.ok("Đã tạo liên kết đặt lại mật khẩu", userService.issuePasswordResetForUser(id, authService));
    }

    @GetMapping("/users/technicians")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<List<UserDtos.UserResponse>> listTechnicians() {
        return ApiResponse.ok(userService.getActiveTechnicians());
    }

    @GetMapping("/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<UserDtos.RoleResponse>> listRoles() {
        return ApiResponse.ok(userService.getAllRoles());
    }

    @GetMapping("/activity-logs")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<PageResponse<UserDtos.ActivityLogResponse>> listLogs(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) java.time.LocalDate from,
            @RequestParam(required = false) java.time.LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(PageResponse.from(activityLogService.search(keyword, entityType, from, to, pageable), x -> x));
    }

    @GetMapping("/settings/public")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, String>> getPublicBuildingInfo() {
        Map<String, String> info = new java.util.LinkedHashMap<>();
        info.put("buildingName", settingService.getValue("BUILDING_NAME", "HomeHub BuildingCare"));
        info.put("buildingAddress", settingService.getValue("BUILDING_ADDRESS", ""));
        return ApiResponse.ok(info);
    }

    @GetMapping("/settings")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<List<NotificationDtos.SystemSettingDto>> getSettings() {
        return ApiResponse.ok(settingService.getAllSettings());
    }

    @PutMapping("/settings/{key}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<NotificationDtos.SystemSettingDto> updateSetting(
            @PathVariable String key,
            @Valid @RequestBody NotificationDtos.UpdateSettingRequest req) {
        return ApiResponse.ok("Cập nhật cấu hình thành công", settingService.updateSetting(key, req.getSettingValue()));
    }
}
