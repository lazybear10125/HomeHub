package com.buildingcare.dto.user;

import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public final class UserDtos {
    private UserDtos() {}

    @Data
    public static class CreateUserRequest {
        @NotBlank(message = "Tên đăng nhập không được để trống")
        @Size(min = 3, max = 60, message = "Tên đăng nhập từ 3 đến 60 ký tự")
        private String username;

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 6, max = 100, message = "Mật khẩu tối thiểu 6 ký tự")
        private String password;

        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 120)
        private String fullName;

        @Email(message = "Email không hợp lệ")
        private String email;

        @Size(max = 20)
        private String phone;

        @NotEmpty(message = "Phải chọn ít nhất một vai trò")
        private Set<RoleCode> roles;
    }

    @Data
    public static class UpdateUserRequest {
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 120)
        private String fullName;

        @Email(message = "Email không hợp lệ")
        private String email;

        @Size(max = 20)
        private String phone;

        private String avatarUrl;
    }

    @Data
    public static class AssignRolesRequest {
        @NotEmpty(message = "Danh sách vai trò không được rỗng")
        private Set<RoleCode> roles;
    }

    @Data
    public static class UpdateStatusRequest {
        private UserStatus status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserResponse {
        private Long id;
        private String username;
        private String fullName;
        private String email;
        private String phone;
        private String avatarUrl;
        private UserStatus status;
        private List<String> roles;
        private LocalDateTime lastLoginAt;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoleResponse {
        private Long id;
        private RoleCode code;
        private String name;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActivityLogResponse {
        private Long id;
        private Long userId;
        private String username;
        private String action;
        private String entityType;
        private Long entityId;
        private String details;
        private String ipAddress;
        private LocalDateTime createdAt;
    }
}
