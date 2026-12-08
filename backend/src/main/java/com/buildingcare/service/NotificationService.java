package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.notification.NotificationDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.AnnouncementTargetType;
import com.buildingcare.entity.enums.AnnouncementType;
import com.buildingcare.entity.enums.NotificationType;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AnnouncementRepository announcementRepository;
    private final ApartmentRepository apartmentRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    @Transactional
    public void notifyUser(User user, String title, String content, NotificationType type, String refType, Long refId) {
        if (user == null) {
            return;
        }
        Notification notification = Notification.builder()
                .user(user)
                .title(title)
                .content(content)
                .type(type)
                .referenceType(refType)
                .referenceId(refId)
                .read(false)
                .build();
        notificationRepository.save(notification);
    }

    @Transactional
    public void notifyApartmentResidents(Long apartmentId, String title, String content,
                                         NotificationType type, String refType, Long refId) {
        List<ApartmentResident> links = apartmentResidentRepository.findActiveWithUserByApartmentId(apartmentId);
        Set<Long> notifiedUserIds = new HashSet<>();
        for (ApartmentResident link : links) {
            User user = link.getResident().getUser();
            if (user != null && notifiedUserIds.add(user.getId())) {
                notifyUser(user, title, content, type, refType, refId);
            }
        }
        List<ApartmentOwner> ownerLinks = apartmentOwnerRepository.findActiveWithUserByApartmentId(apartmentId);
        for (ApartmentOwner ownerLink : ownerLinks) {
            User user = ownerLink.getResident().getUser();
            if (user != null && notifiedUserIds.add(user.getId())) {
                notifyUser(user, title, content, type, refType, refId);
            }
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDtos.NotificationResponse> getMyNotifications(Pageable pageable) {
        Long userId = SecurityUtils.getCurrentUserId();
        Page<Notification> page = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PageResponse.from(page, this::toNotificationDto);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount() {
        return notificationRepository.countByUserIdAndReadFalse(SecurityUtils.getCurrentUserId());
    }

    @Transactional
    public NotificationDtos.NotificationResponse markAsRead(Long notificationId) {
        Long userId = SecurityUtils.getCurrentUserId();
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo"));
        if (!notification.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Bạn không có quyền truy cập thông báo của người khác");
        }
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);
        }
        return toNotificationDto(notification);
    }

    @Transactional
    public void markAllAsRead() {
        notificationRepository.markAllReadByUserId(SecurityUtils.getCurrentUserId(), LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDtos.AnnouncementResponse> searchAnnouncements(String keyword,
                                                                                   AnnouncementType type,
                                                                                   Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<Announcement> page = announcementRepository.searchAnnouncements(kw, type, pageable);
        return PageResponse.from(page, this::toAnnouncementDto);
    }

    @Transactional
    public NotificationDtos.AnnouncementResponse createAnnouncement(NotificationDtos.CreateAnnouncementRequest req) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        User creator = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người tạo"));

        AnnouncementTargetType targetType = req.getTargetType() != null
                ? req.getTargetType()
                : AnnouncementTargetType.ALL_RESIDENTS;
        AnnouncementType announcementType = req.getAnnouncementType() != null
                ? req.getAnnouncementType()
                : AnnouncementType.GENERAL;

        Apartment targetApartment = null;
        if (targetType == AnnouncementTargetType.APARTMENT) {
            if (req.getTargetApartmentId() == null) {
                throw new BusinessException("Vui lòng chọn căn hộ nhận thông báo");
            }
            targetApartment = apartmentRepository.findByIdAndDeletedAtIsNull(req.getTargetApartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        }

        Announcement announcement = Announcement.builder()
                .title(req.getTitle().trim())
                .content(req.getContent().trim())
                .targetType(targetType)
                .targetRole(req.getTargetRole())
                .targetApartment(targetApartment)
                .announcementType(announcementType)
                .createdBy(creator)
                .publishedAt(LocalDateTime.now())
                .build();
        announcement = announcementRepository.save(announcement);

        fanOutAnnouncementNotifications(announcement);
        activityLogService.log(currentUserId, creator.getUsername(), "CREATE_ANNOUNCEMENT",
                "ANNOUNCEMENT", announcement.getId(), "Phát hành thông báo: " + announcement.getTitle());

        return toAnnouncementDto(announcement);
    }

    private void fanOutAnnouncementNotifications(Announcement announcement) {
        String preview = announcement.getContent().length() > 180
                ? announcement.getContent().substring(0, 177) + "..."
                : announcement.getContent();

        if (announcement.getTargetType() == AnnouncementTargetType.APARTMENT && announcement.getTargetApartment() != null) {
            notifyApartmentResidents(announcement.getTargetApartment().getId(),
                    announcement.getTitle(), preview,
                    NotificationType.ANNOUNCEMENT, "ANNOUNCEMENT", announcement.getId());
            return;
        }

        RoleCode targetRole = RoleCode.RESIDENT;
        if (announcement.getTargetType() == AnnouncementTargetType.ROLE && announcement.getTargetRole() != null) {
            try {
                targetRole = RoleCode.valueOf(announcement.getTargetRole().trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
                throw new BusinessException("Vai trò nhận thông báo không hợp lệ");
            }
        }
        List<User> recipients = userRepository.findActiveByRole(targetRole);
        for (User user : recipients) {
            notifyUser(user, announcement.getTitle(), preview,
                    NotificationType.ANNOUNCEMENT, "ANNOUNCEMENT", announcement.getId());
        }
    }

    private NotificationDtos.NotificationResponse toNotificationDto(Notification n) {
        return NotificationDtos.NotificationResponse.builder()
                .id(n.getId())
                .title(n.getTitle())
                .content(n.getContent())
                .type(n.getType())
                .referenceType(n.getReferenceType())
                .referenceId(n.getReferenceId())
                .read(n.isRead())
                .readAt(n.getReadAt())
                .createdAt(n.getCreatedAt())
                .build();
    }

    private NotificationDtos.AnnouncementResponse toAnnouncementDto(Announcement a) {
        return NotificationDtos.AnnouncementResponse.builder()
                .id(a.getId())
                .title(a.getTitle())
                .content(a.getContent())
                .targetType(a.getTargetType())
                .targetRole(a.getTargetRole())
                .targetApartmentId(a.getTargetApartment() != null ? a.getTargetApartment().getId() : null)
                .targetApartmentCode(a.getTargetApartment() != null ? a.getTargetApartment().getApartmentCode() : null)
                .announcementType(a.getAnnouncementType())
                .createdByName(a.getCreatedBy().getFullName())
                .publishedAt(a.getPublishedAt())
                .build();
    }
}
