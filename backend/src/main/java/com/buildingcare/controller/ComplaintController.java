package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.complaint.ComplaintDtos;
import com.buildingcare.entity.enums.ComplaintPriority;
import com.buildingcare.entity.enums.ComplaintStatus;
import com.buildingcare.service.ComplaintService;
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
public class ComplaintController {

    private final ComplaintService complaintService;

    @GetMapping("/complaint-categories")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<ComplaintDtos.CategoryResponse>> listCategories() {
        return ApiResponse.ok(complaintService.getActiveCategories());
    }

    @GetMapping("/complaints")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<PageResponse<ComplaintDtos.ComplaintResponse>> listComplaints(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) ComplaintPriority priority,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(complaintService.searchComplaints(keyword, status, priority, categoryId, apartmentId, pageable));
    }

    @GetMapping("/complaints/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN', 'RESIDENT')")
    public ApiResponse<ComplaintDtos.ComplaintResponse> getComplaint(@PathVariable Long id) {
        return ApiResponse.ok(complaintService.getById(id));
    }

    @PostMapping("/complaints")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<ComplaintDtos.ComplaintResponse> createComplaint(
            @Valid @RequestBody ComplaintDtos.CreateComplaintRequest req) {
        return ApiResponse.ok("Gửi phản ánh thành công", complaintService.createComplaint(req));
    }

    @PostMapping("/complaints/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ComplaintDtos.ComplaintResponse> confirmComplaint(
            @PathVariable Long id,
            @RequestBody(required = false) ComplaintDtos.ConfirmComplaintRequest req) {
        return ApiResponse.ok("Đã xác nhận phản ánh", complaintService.confirmComplaint(id, req));
    }

    @PostMapping("/complaints/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ComplaintDtos.ComplaintResponse> rejectComplaint(
            @PathVariable Long id,
            @Valid @RequestBody ComplaintDtos.RejectComplaintRequest req) {
        return ApiResponse.ok("Đã từ chối phản ánh", complaintService.rejectComplaint(id, req));
    }

    @PatchMapping("/complaints/{id}/status")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public ApiResponse<ComplaintDtos.ComplaintResponse> updateStatusByTechnician(
            @PathVariable Long id,
            @Valid @RequestBody ComplaintDtos.UpdateComplaintStatusRequest req) {
        return ApiResponse.ok("Cập nhật trạng thái thành công", complaintService.updateStatusByTechnician(id, req));
    }

    @PostMapping("/complaints/{id}/close")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ComplaintDtos.ComplaintResponse> closeComplaint(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String note = body != null ? body.get("note") : null;
        return ApiResponse.ok("Đã đóng phản ánh", complaintService.closeComplaint(id, note));
    }

    @PostMapping("/complaints/{id}/reopen")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ComplaintDtos.ComplaintResponse> reopenComplaint(
            @PathVariable Long id,
            @Valid @RequestBody ComplaintDtos.ReopenComplaintRequest req) {
        return ApiResponse.ok("Đã gửi yêu cầu xử lý lại", complaintService.reopenComplaint(id, req));
    }

    @PostMapping("/complaints/{id}/attachments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN', 'RESIDENT')")
    public ApiResponse<ComplaintDtos.AttachmentDto> addAttachment(
            @PathVariable Long id,
            @Valid @RequestBody ComplaintDtos.AttachmentInput req) {
        return ApiResponse.ok("Đính kèm tệp thành công", complaintService.addAttachment(id, req));
    }

    @PostMapping("/complaint-assignments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ComplaintDtos.AssignmentDto> assignTechnician(
            @Valid @RequestBody ComplaintDtos.AssignTechnicianRequest req) {
        return ApiResponse.ok("Phân công kỹ thuật viên thành công", complaintService.assignTechnician(req));
    }

    @GetMapping("/complaint-assignments/my-tasks")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public ApiResponse<PageResponse<ComplaintDtos.AssignmentDto>> myTasks(
            @RequestParam(defaultValue = "true") boolean onlyCurrent,
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "assignedAt"));
        return ApiResponse.ok(complaintService.getMyTechnicianTasks(onlyCurrent, status, pageable));
    }

    @PostMapping("/complaint-assignments/{id}/accept")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public ApiResponse<ComplaintDtos.AssignmentDto> acceptTask(@PathVariable Long id) {
        return ApiResponse.ok("Đã tiếp nhận nhiệm vụ", complaintService.acceptTask(id));
    }

    @PostMapping("/complaint-assignments/{id}/return")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public ApiResponse<ComplaintDtos.AssignmentDto> returnTask(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ApiResponse.ok("Đã trả lại nhiệm vụ cho Ban quản lý", complaintService.returnTask(id, reason));
    }

    @PostMapping("/complaint-comments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN', 'RESIDENT')")
    public ApiResponse<ComplaintDtos.CommentDto> addComment(@Valid @RequestBody ComplaintDtos.CreateCommentRequest req) {
        return ApiResponse.ok("Gửi bình luận thành công", complaintService.addComment(req));
    }

    @PostMapping("/complaint-ratings")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<ComplaintDtos.RatingDto> submitRating(@Valid @RequestBody ComplaintDtos.CreateRatingRequest req) {
        return ApiResponse.ok("Cảm ơn bạn đã đánh giá", complaintService.submitRating(req));
    }
}
