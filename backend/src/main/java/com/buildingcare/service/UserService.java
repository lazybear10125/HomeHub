package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.user.UserDtos;
import com.buildingcare.entity.Role;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.RefreshTokenRepository;
import com.buildingcare.repository.RoleRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ActivityLogService activityLogService;

    @Transactional(readOnly = true)
    public PageResponse<UserDtos.UserResponse> searchUsers(String keyword, UserStatus status, RoleCode roleCode, Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<User> page = userRepository.searchUsers(kw, status, roleCode, pageable);
        return PageResponse.from(page, this::toUserDto);
    }

    @Transactional(readOnly = true)
    public UserDtos.UserResponse getById(Long id) {
        User user = userRepository.findByIdWithRoles(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
        return toUserDto(user);
    }

    @Transactional
    public UserDtos.UserResponse createUser(UserDtos.CreateUserRequest req) {
        String username = req.getUsername().trim();
        if (userRepository.existsByUsernameAndDeletedAtIsNull(username)) {
            throw new ConflictException("Tên đăng nhập đã tồn tại");
        }
        String email = (req.getEmail() != null && !req.getEmail().isBlank()) ? req.getEmail().trim() : null;
        if (email != null && userRepository.existsByEmailAndDeletedAtIsNull(email)) {
            throw new ConflictException("Email đã được sử dụng");
        }

        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(req.getPassword()))
                .fullName(req.getFullName().trim())
                .email(email)
                .phone(req.getPhone() != null ? req.getPhone().trim() : null)
                .status(UserStatus.ACTIVE)
                .build();

        assignRoleEntities(user, req.getRoles());
        user = userRepository.save(user);

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "CREATE_USER", "USER", user.getId(), "Tạo tài khoản " + user.getUsername());
        return toUserDto(user);
    }

    @Transactional
    public UserDtos.UserResponse updateUser(Long id, UserDtos.UpdateUserRequest req) {
        User user = userRepository.findByIdWithRoles(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));

        String email = (req.getEmail() != null && !req.getEmail().isBlank()) ? req.getEmail().trim() : null;
        if (email != null && !email.equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmailAndDeletedAtIsNull(email)) {
            throw new ConflictException("Email đã được sử dụng bởi tài khoản khác");
        }

        user.setFullName(req.getFullName().trim());
        user.setEmail(email);
        user.setPhone(req.getPhone() != null ? req.getPhone().trim() : null);
        if (req.getAvatarUrl() != null) {
            user.setAvatarUrl(req.getAvatarUrl().trim());
        }
        user = userRepository.save(user);

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "UPDATE_USER", "USER", user.getId(), "Cập nhật thông tin tài khoản " + user.getUsername());
        return toUserDto(user);
    }

    @Transactional
    public UserDtos.UserResponse updateStatus(Long id, UserStatus status) {
        if (status == null) {
            throw new BusinessException("Trạng thái tài khoản không hợp lệ");
        }
        User user = userRepository.findByIdWithRoles(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
        if (user.getId().equals(SecurityUtils.getCurrentUserId()) && status == UserStatus.LOCKED) {
            throw new BusinessException("Không thể tự khóa tài khoản đang đăng nhập");
        }
        user.setStatus(status);
        user = userRepository.save(user);
        if (status == UserStatus.LOCKED) {
            refreshTokenRepository.revokeAllByUserId(user.getId(), LocalDateTime.now());
        }
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "UPDATE_USER_STATUS", "USER", user.getId(), "Đổi trạng thái thành " + status.name());
        return toUserDto(user);
    }

    @Transactional
    public UserDtos.UserResponse assignRoles(Long id, Set<RoleCode> roleCodes) {
        User user = userRepository.findByIdWithRoles(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
        user.getUserRoles().clear();
        userRepository.flush();
        assignRoleEntities(user, roleCodes);
        user = userRepository.save(user);

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "ASSIGN_ROLES", "USER", user.getId(), "Cập nhật vai trò: " + roleCodes);
        return toUserDto(user);
    }

    @Transactional(readOnly = true)
    public List<UserDtos.RoleResponse> getAllRoles() {
        return roleRepository.findAll().stream()
                .map(r -> UserDtos.RoleResponse.builder()
                        .id(r.getId())
                        .code(r.getCode())
                        .name(r.getName())
                        .description(r.getDescription())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserDtos.UserResponse> getActiveTechnicians() {
        return userRepository.findActiveByRole(RoleCode.TECHNICIAN).stream()
                .map(this::toUserDto)
                .toList();
    }

    private void assignRoleEntities(User user, Set<RoleCode> roleCodes) {
        for (RoleCode code : roleCodes) {
            Role role = roleRepository.findByCode(code)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vai trò " + code));
            user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        }
    }

    public UserDtos.UserResponse toUserDto(User user) {
        List<String> roles = user.getUserRoles().stream()
                .map(ur -> ur.getRole().getCode().name())
                .sorted()
                .toList();
        return UserDtos.UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .status(user.getStatus())
                .roles(roles)
                .lastLoginAt(user.getLastLoginAt())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
