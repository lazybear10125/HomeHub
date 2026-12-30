package com.buildingcare.service;

import com.buildingcare.entity.Resident;
import com.buildingcare.entity.Role;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.ResidentRepository;
import com.buildingcare.repository.RoleRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResidencyOfflineAccountService {

    private final ResidentRepository residentRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final EmailService emailService;
    private final ActivityLogService activityLogService;

    public Resident resolveOrCreateOfflineResident(String fullName, String email, String phone, String idCard) {
        if (idCard != null) {
            Optional<Resident> byIdCard = residentRepository.findFirstByIdCardNumberAndDeletedAtIsNull(idCard);
            if (byIdCard.isPresent()) {
                return ensureUserLinkedToResident(byIdCard.get(), fullName, email, phone);
            }
        }
        if (email != null) {
            Optional<User> existingUser = userRepository.findByEmailWithRoles(email);
            if (existingUser.isPresent()) {
                User u = existingUser.get();
                return residentRepository.findByUserIdAndDeletedAtIsNull(u.getId())
                        .orElseGet(() -> residentRepository.save(Resident.builder()
                                .user(u)
                                .fullName(fullName)
                                .phone(phone)
                                .email(email)
                                .idCardNumber(idCard)
                                .status("ACTIVE")
                                .build()));
            }
        }
        Optional<User> userByPhone = userRepository.findByPhoneWithRoles(phone);
        if (userByPhone.isPresent()) {
            User u = userByPhone.get();
            return residentRepository.findByUserIdAndDeletedAtIsNull(u.getId())
                    .orElseGet(() -> residentRepository.save(Resident.builder()
                            .user(u)
                            .fullName(fullName)
                            .phone(phone)
                            .email(email != null ? email : u.getEmail())
                            .idCardNumber(idCard)
                            .status("ACTIVE")
                            .build()));
        }
        Optional<Resident> orphanResident = residentRepository.findFirstByPhoneAndUserIsNullAndDeletedAtIsNull(phone);
        if (orphanResident.isEmpty() && email != null) {
            orphanResident = residentRepository.findFirstByEmailIgnoreCaseAndUserIsNullAndDeletedAtIsNull(email);
        }
        if (orphanResident.isPresent()) {
            Resident existing = orphanResident.get();
            if (idCard != null && (existing.getIdCardNumber() == null || existing.getIdCardNumber().isBlank())) {
                existing.setIdCardNumber(idCard);
                residentRepository.save(existing);
            }
            return ensureUserLinkedToResident(existing, fullName, email, phone);
        }

        User newUser = createOfflineResidentUser(fullName, email, phone);
        return residentRepository.save(Resident.builder()
                .user(newUser)
                .fullName(fullName)
                .phone(phone)
                .email(email != null ? email : newUser.getEmail())
                .idCardNumber(idCard)
                .status("ACTIVE")
                .build());
    }

    private Resident ensureUserLinkedToResident(Resident resident, String fullName, String email, String phone) {
        if (resident.getUser() != null) {
            return resident;
        }
        User user = createOfflineResidentUser(
                fullName,
                email != null ? email : trimLowerOrNull(resident.getEmail()),
                phone != null ? phone : resident.getPhone());
        resident.setUser(user);
        return residentRepository.save(resident);
    }

    private User createOfflineResidentUser(String fullName, String email, String phone) {
        String baseUsername = email != null
                ? email.split("@")[0].replaceAll("[^a-zA-Z0-9._-]", "")
                : "res_" + phone.replaceAll("\\D", "");
        if (baseUsername.isBlank()) {
            baseUsername = "resident";
        }
        String candidate = baseUsername;
        int suffix = 1;
        while (userRepository.existsByUsernameAndDeletedAtIsNull(candidate)) {
            candidate = baseUsername + suffix++;
        }
        if (email != null && userRepository.existsByEmailAndDeletedAtIsNull(email)) {
            throw new ConflictException("Email " + email + " đã thuộc về một tài khoản khác");
        }
        if (phone != null && userRepository.existsByPhoneAndDeletedAtIsNull(phone)) {
            throw new ConflictException("Số điện thoại " + phone + " đã thuộc về một tài khoản khác");
        }
        Role residentRole = roleRepository.findByCode(RoleCode.RESIDENT)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vai trò RESIDENT"));
        String randomSecret = UUID.randomUUID().toString();
        User user = User.builder()
                .username(candidate)
                .passwordHash(passwordEncoder.encode(randomSecret))
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(residentRole).build());
        User saved = userRepository.save(user);
        try {
            if (email != null && emailService.isSmtpConfigured()) {
                authService.createAndEmailResetLink(saved, false);
            }
        } catch (RuntimeException ex) {
            log.warn("Could not dispatch activation email for offline resident {}: {}", candidate, ex.getMessage());
        }
        return saved;
    }

    @Transactional
    public Map<String, Object> issueResidentActivation(Long residentId) {
        Resident resident = residentRepository.findByIdAndDeletedAtIsNull(residentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cư dân"));
        User user = resident.getUser();
        if (user == null) {
            throw new BusinessException("Cư dân chưa được liên kết với tài khoản đăng nhập");
        }
        AuthService.ResetLinkDispatch dispatch = authService.createAndEmailResetLink(user, false);
        Long actorId = SecurityUtils.getCurrentUserId();
        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng ID " + actorId));
        activityLogService.log(actor.getId(), actor.getUsername(), "ISSUE_ACTIVATION",
                "RESIDENT", resident.getId(),
                "Cấp liên kết kích hoạt tài khoản cho cư dân " + resident.getFullName());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("username", user.getUsername());
        result.put("emailSent", dispatch.emailDelivered());
        if (!dispatch.emailDelivered()) {
            result.put("activationLink", dispatch.resetLink());
        }
        return result;
    }

    private String trimLowerOrNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim().toLowerCase(Locale.ROOT);
    }
}
