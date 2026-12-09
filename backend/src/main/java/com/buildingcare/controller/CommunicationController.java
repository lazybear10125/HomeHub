package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.notification.NotificationDtos;
import com.buildingcare.entity.enums.AnnouncementType;
import com.buildingcare.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CommunicationController {

    private final NotificationService notificationService;

    @GetMapping("/announcements")
    public ApiResponse<PageResponse<NotificationDtos.AnnouncementResponse>> listAnnouncements(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) AnnouncementType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "publishedAt"));
        return ApiResponse.ok(notificationService.searchAnnouncements(keyword, type, pageable));
    }

    @GetMapping("/announcements/{id}")
    public ApiResponse<NotificationDtos.AnnouncementResponse> getAnnouncement(@PathVariable Long id) {
        return ApiResponse.ok(notificationService.getAnnouncementDetail(id));
    }

    @PostMapping("/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<NotificationDtos.AnnouncementResponse> createAnnouncement(
            @Valid @RequestBody NotificationDtos.CreateAnnouncementRequest req) {
        return ApiResponse.ok("Phát hành thông báo thành công", notificationService.createAnnouncement(req));
    }

    @GetMapping("/notifications")
    public ApiResponse<PageResponse<NotificationDtos.NotificationResponse>> myNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ApiResponse.ok(notificationService.getMyNotifications(pageable));
    }

    @GetMapping("/notifications/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount() {
        return ApiResponse.ok(Map.of("unreadCount", notificationService.getUnreadCount()));
    }

    @PatchMapping("/notifications/{id}/read")
    public ApiResponse<NotificationDtos.NotificationResponse> markRead(@PathVariable Long id) {
        return ApiResponse.ok(notificationService.markAsRead(id));
    }

    @PatchMapping("/notifications/read-all")
    public ApiResponse<Void> markAllRead() {
        notificationService.markAllAsRead();
        return ApiResponse.ok("Đã đánh dấu tất cả thông báo đã đọc", null);
    }
}
