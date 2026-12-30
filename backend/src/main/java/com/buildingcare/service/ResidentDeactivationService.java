package com.buildingcare.service;

import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.event.ChatMembershipSyncEvent;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.integrations.SyncChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ResidentDeactivationService {

    private final ResidentRepository residentRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ApartmentContractRepository apartmentContractRepository;
    private final VehicleRepository vehicleRepository;
    private final ResidencyRequestRepository residencyRequestRepository;
    private final ResidentInvitationRepository residentInvitationRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ActivityLogService activityLogService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public BuildingDtos.ResidentDeactivationPreviewResponse previewDeactivation(Long residentId) {
        Resident resident = findActiveResidentOrThrow(residentId);
        List<String> blockReasons = collectBlockReasons(residentId);

        long activeVehicles = vehicleRepository.findByResidentIdAndStatus(residentId, VehicleStatus.ACTIVE).size();
        long pendingRequests = residencyRequestRepository.findByResidentIdAndStatusIn(
                residentId, List.of(ResidencyRequestStatus.PENDING, ResidencyRequestStatus.NEED_MORE_INFO)).size();
        long pendingInvitations = residentInvitationRepository.findPendingForResident(
                residentId, resident.getEmail(), resident.getPhone()).size();

        UserAccountImpact accountImpact = inspectLinkedAccount(resident);

        return BuildingDtos.ResidentDeactivationPreviewResponse.builder()
                .residentId(resident.getId())
                .fullName(resident.getFullName())
                .blocked(!blockReasons.isEmpty())
                .blockReasons(blockReasons)
                .activeVehicleCount(activeVehicles)
                .pendingRequestCount(pendingRequests)
                .pendingInvitationCount(pendingInvitations)
                .hasLinkedUser(accountImpact.hasLinkedUser())
                .linkedUsername(accountImpact.username())
                .willLockAccount(accountImpact.willLockAccount())
                .accountNote(accountImpact.note())
                .build();
    }

    @Transactional
    public BuildingDtos.ResidentDeactivateResponse deactivateResident(Long residentId) {
        Resident resident = findActiveResidentOrThrow(residentId);
        List<String> blockReasons = collectBlockReasons(residentId);
        if (!blockReasons.isEmpty()) {
            throw new BusinessException(String.join(" ", blockReasons));
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDate today = LocalDate.now();
        Long actorId = SecurityUtils.getCurrentUserId();
        String actorUsername = SecurityUtils.getCurrentUser().getUsername();
        User actorUser = actorId != null ? userRepository.findById(actorId).orElse(null) : null;

        int deactivatedVehicles = deactivateActiveVehicles(residentId, today);
        int cancelledRequests = cancelPendingRequests(residentId, actorUser, now);
        int cancelledInvitations = cancelPendingInvitations(resident);

        UserAccountImpact accountImpact = inspectLinkedAccount(resident);
        boolean accountLocked = false;
        String skippedReason = null;
        if (accountImpact.hasLinkedUser()) {
            User linkedUser = accountImpact.user();
            if (accountImpact.willLockAccount()) {
                linkedUser.setStatus(UserStatus.LOCKED);
                userRepository.save(linkedUser);
                refreshTokenRepository.revokeAllByUserId(linkedUser.getId(), now);
                accountLocked = true;
            } else {
                skippedReason = accountImpact.note();
            }
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(linkedUser.getId()));
        }

        resident.setStatus("INACTIVE");
        resident.setDeletedAt(now);
        residentRepository.save(resident);

        StringBuilder summary = new StringBuilder("Đã vô hiệu hóa hồ sơ cư dân ").append(resident.getFullName());
        if (deactivatedVehicles > 0) {
            summary.append("; ngừng ").append(deactivatedVehicles).append(" phương tiện");
        }
        if (cancelledRequests > 0 || cancelledInvitations > 0) {
            summary.append("; hủy ").append(cancelledRequests).append(" yêu cầu cư trú và ")
                    .append(cancelledInvitations).append(" lời mời đang chờ");
        }
        if (accountLocked) {
            summary.append("; đã khóa tài khoản liên kết ").append(accountImpact.username());
        } else if (skippedReason != null) {
            summary.append("; ").append(skippedReason);
        }

        activityLogService.log(actorId, actorUsername,
                "DEACTIVATE_RESIDENT", "RESIDENT", resident.getId(), summary.toString());
        eventPublisher.publishEvent(new SyncChangeEvent("RESIDENTS", resident.getId(), "UPSERT"));

        return BuildingDtos.ResidentDeactivateResponse.builder()
                .residentId(resident.getId())
                .fullName(resident.getFullName())
                .deactivatedVehicleCount(deactivatedVehicles)
                .cancelledRequestCount(cancelledRequests)
                .cancelledInvitationCount(cancelledInvitations)
                .accountLocked(accountLocked)
                .accountLockSkippedReason(skippedReason)
                .message(summary.toString())
                .build();
    }

    private Resident findActiveResidentOrThrow(Long residentId) {
        return residentRepository.findByIdAndDeletedAtIsNull(residentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cư dân hoặc hồ sơ đã bị vô hiệu hóa"));
    }

    private List<String> collectBlockReasons(Long residentId) {
        List<String> reasons = new ArrayList<>();
        long activeResidencies = apartmentResidentRepository.countByResidentIdAndActiveTrue(residentId);
        if (activeResidencies > 0) {
            reasons.add("Cư dân vẫn đang có " + activeResidencies
                    + " quan hệ cư trú đang hoạt động. Vui lòng kết thúc cư trú trước khi vô hiệu hóa.");
        }
        long activeOwnerships = apartmentOwnerRepository.countByResidentIdAndActiveTrue(residentId);
        if (activeOwnerships > 0) {
            reasons.add("Cư dân vẫn đang đứng tên sở hữu " + activeOwnerships
                    + " căn hộ. Vui lòng kết thúc quyền sở hữu trước khi vô hiệu hóa.");
        }
        long activeContracts = apartmentContractRepository.countBySignerResidentIdAndStatusAndDeletedAtIsNull(
                residentId, ContractStatus.ACTIVE);
        if (activeContracts > 0) {
            reasons.add("Cư dân vẫn đang là người ký của " + activeContracts
                    + " hợp đồng còn hiệu lực. Vui lòng chấm dứt hoặc chuyển người ký hợp đồng trước.");
        }
        return reasons;
    }

    private int deactivateActiveVehicles(Long residentId, LocalDate today) {
        List<Vehicle> activeVehicles = vehicleRepository.findByResidentIdAndStatus(residentId, VehicleStatus.ACTIVE);
        for (Vehicle vehicle : activeVehicles) {
            vehicle.setStatus(VehicleStatus.INACTIVE);
            vehicle.setDeactivatedAt(today);
            vehicle.setNote("Ngừng đăng ký do vô hiệu hóa hồ sơ cư dân");
            vehicleRepository.save(vehicle);
        }
        return activeVehicles.size();
    }

    private int cancelPendingRequests(Long residentId, User actorUser, LocalDateTime now) {
        List<ResidencyRequest> pending = residencyRequestRepository.findByResidentIdAndStatusIn(
                residentId, List.of(ResidencyRequestStatus.PENDING, ResidencyRequestStatus.NEED_MORE_INFO));
        for (ResidencyRequest req : pending) {
            req.setStatus(ResidencyRequestStatus.CANCELLED);
            req.setActiveDedupeKey(null);
            req.setReviewedBy(actorUser);
            req.setReviewedAt(now);
            req.setRejectionReason("Hủy tự động do vô hiệu hóa hồ sơ cư dân");
            residencyRequestRepository.save(req);
        }
        return pending.size();
    }

    private int cancelPendingInvitations(Resident resident) {
        List<ResidentInvitation> pending = residentInvitationRepository.findPendingForResident(
                resident.getId(), resident.getEmail(), resident.getPhone());
        for (ResidentInvitation inv : pending) {
            inv.setStatus(InvitationStatus.CANCELLED);
            inv.setNote("Hủy tự động do vô hiệu hóa hồ sơ cư dân");
            residentInvitationRepository.save(inv);
        }
        return pending.size();
    }

    private UserAccountImpact inspectLinkedAccount(Resident resident) {
        if (resident.getUser() == null) {
            return new UserAccountImpact(false, null, null, false, "Cư dân chưa liên kết tài khoản đăng nhập.");
        }
        User user = userRepository.findByIdWithRoles(resident.getUser().getId())
                .orElse(resident.getUser());
        List<String> otherRoles = user.getUserRoles().stream()
                .map(ur -> ur.getRole().getCode())
                .filter(code -> code != RoleCode.RESIDENT)
                .map(Enum::name)
                .sorted()
                .toList();
        if (otherRoles.isEmpty()) {
            return new UserAccountImpact(
                    true,
                    user,
                    user.getUsername(),
                    true,
                    "Tài khoản \"" + user.getUsername() + "\" sẽ bị khóa và thu hồi toàn bộ refresh token.");
        }
        return new UserAccountImpact(
                true,
                user,
                user.getUsername(),
                false,
                "Tài khoản \"" + user.getUsername() + "\" còn vai trò khác ("
                        + String.join(", ", otherRoles) + ") nên sẽ KHÔNG bị khóa.");
    }

    private record UserAccountImpact(
            boolean hasLinkedUser,
            User user,
            String username,
            boolean willLockAccount,
            String note) {
    }
}
