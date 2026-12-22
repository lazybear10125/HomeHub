package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.complaint.ComplaintDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.integrations.SyncChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ComplaintService {

    private static final Map<ComplaintStatus, Set<ComplaintStatus>> TECHNICIAN_TRANSITIONS = Map.of(
            ComplaintStatus.ASSIGNED, Set.of(ComplaintStatus.IN_PROGRESS),
            ComplaintStatus.IN_PROGRESS, Set.of(ComplaintStatus.WAITING_RESIDENT, ComplaintStatus.RESOLVED),
            ComplaintStatus.WAITING_RESIDENT, Set.of(ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED)
    );

    private final ComplaintRepository complaintRepository;
    private final ComplaintCategoryRepository categoryRepository;
    private final ComplaintAttachmentRepository attachmentRepository;
    private final ComplaintAssignmentRepository assignmentRepository;
    private final ComplaintCommentRepository commentRepository;
    private final ComplaintStatusHistoryRepository statusHistoryRepository;
    private final ComplaintRatingRepository ratingRepository;
    private final HvacEquipmentRepository hvacEquipmentRepository;
    private final ApartmentRepository apartmentRepository;
    private final UserRepository userRepository;
    private final BuildingService buildingService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<ComplaintDtos.CategoryResponse> getActiveCategories() {
        return categoryRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(c -> ComplaintDtos.CategoryResponse.builder()
                        .id(c.getId())
                        .code(c.getCode())
                        .name(c.getName())
                        .description(c.getDescription())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ComplaintDtos.ComplaintResponse> searchComplaints(String keyword,
                                                                       ComplaintStatus status,
                                                                       ComplaintPriority priority,
                                                                       Long categoryId,
                                                                       Long apartmentId,
                                                                       Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Long residentIdFilter = null;

        if (isResidentOnly()) {
            Optional<Resident> residentOpt = buildingService.findResidentByUserId(SecurityUtils.getCurrentUserId());
            if (residentOpt.isEmpty()) {
                return PageResponse.from(Page.<Complaint>empty(pageable), c -> toDto(c, false));
            }
            residentIdFilter = residentOpt.get().getId();
            if (apartmentId != null) {
                buildingService.requireResidentApartmentAccess(SecurityUtils.getCurrentUserId(), apartmentId);
            }
        }

        Page<Complaint> page = complaintRepository.searchComplaints(
                kw, status, priority, categoryId, apartmentId, residentIdFilter, pageable);
        return PageResponse.from(page, c -> toDto(c, false));
    }

    @Transactional(readOnly = true)
    public ComplaintDtos.ComplaintResponse getById(Long id) {
        Complaint complaint = findComplaintOrThrow(id);
        enforceReadAccess(complaint);
        return toDto(complaint, true);
    }

    @Transactional
    public ComplaintDtos.ComplaintResponse createComplaint(ComplaintDtos.CreateComplaintRequest req) {
        return createComplaintInternal(req, null, null, null, null, "Cư dân gửi phản ánh mới", "CREATE_COMPLAINT");
    }

    @Transactional
    public ComplaintDtos.ComplaintResponse createAiAssistedComplaint(
            ComplaintDtos.CreateComplaintRequest req,
            String aiSummary,
            ComplaintPriority aiSuggestedPriority,
            String aiSuggestedCategoryCode,
            String clientRequestId) {
        String normalizedRequestId = (clientRequestId == null || clientRequestId.isBlank()) ? null : clientRequestId.trim();
        if (normalizedRequestId != null) {
            Long userId = SecurityUtils.getCurrentUserId();
            Resident resident = buildingService.getResidentByUserIdOrThrow(userId);
            Optional<Complaint> existing = complaintRepository.findByResidentIdAndClientRequestId(
                    resident.getId(), normalizedRequestId);
            if (existing.isPresent()) {
                return toDto(existing.get(), true);
            }
        }
        return createComplaintInternal(
                req,
                aiSummary != null && !aiSummary.isBlank() ? aiSummary.trim() : null,
                aiSuggestedPriority,
                aiSuggestedCategoryCode != null && !aiSuggestedCategoryCode.isBlank()
                        ? aiSuggestedCategoryCode.trim().toUpperCase()
                        : null,
                normalizedRequestId,
                "Cư dân gửi phản ánh mới qua trợ lý HomeHub AI",
                "CREATE_COMPLAINT_AI");
    }

    private ComplaintDtos.ComplaintResponse createComplaintInternal(
            ComplaintDtos.CreateComplaintRequest req,
            String aiSummary,
            ComplaintPriority aiSuggestedPriority,
            String aiSuggestedCategoryCode,
            String clientRequestId,
            String historyNote,
            String activityAction) {
        Long userId = SecurityUtils.getCurrentUserId();
        User currentUser = findUserOrThrow(userId);
        Resident resident = buildingService.getResidentByUserIdOrThrow(userId);
        buildingService.requireResidentApartmentAccess(userId, req.getApartmentId());

        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(req.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        ComplaintCategory category = categoryRepository.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục phản ánh"));

        HvacEquipment linkedEquipment = null;
        if (req.getHvacEquipmentId() != null) {
            linkedEquipment = hvacEquipmentRepository.findByIdAndDeletedAtIsNull(req.getHvacEquipmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị HVAC liên quan"));
        }

        String code = generateComplaintCode();
        ComplaintPriority priority = req.getPriority() != null ? req.getPriority() : ComplaintPriority.MEDIUM;
        Complaint complaint = Complaint.builder()
                .code(code)
                .apartment(apartment)
                .resident(resident)
                .category(category)
                .hvacEquipment(linkedEquipment)
                .title(req.getTitle().trim())
                .description(req.getDescription().trim())
                .locationDetail(req.getLocationDetail())
                .priority(priority)
                .status(ComplaintStatus.PENDING)
                .dueDate(ScheduledOperationsService.computeDefaultSlaDeadline(LocalDateTime.now(), priority))
                .aiSummary(aiSummary)
                .aiSuggestedPriority(aiSuggestedPriority)
                .aiSuggestedCategoryCode(aiSuggestedCategoryCode)
                .clientRequestId(clientRequestId)
                .build();
        complaint = complaintRepository.save(complaint);

        saveAttachments(complaint, currentUser, req.getAttachments(), AttachmentStage.REPORT);
        appendHistory(complaint, null, ComplaintStatus.PENDING, currentUser, historyNote);

        for (User manager : userRepository.findActiveByRole(RoleCode.MANAGER)) {
            notificationService.notifyUser(manager,
                    "Phản ánh mới " + code,
                    "Căn hộ " + apartment.getApartmentCode() + ": " + complaint.getTitle(),
                    NotificationType.COMPLAINT, "COMPLAINT", complaint.getId());
        }

        activityLogService.log(userId, currentUser.getUsername(), activityAction,
                "COMPLAINT", complaint.getId(), "Tạo phản ánh " + code);
        return toDto(complaint, true);
    }

    @Transactional
    public ComplaintDtos.ComplaintResponse confirmComplaint(Long id, ComplaintDtos.ConfirmComplaintRequest req) {
        Complaint complaint = findComplaintOrThrow(id);
        if (complaint.getStatus() != ComplaintStatus.PENDING) {
            throw new BusinessException("Chỉ có thể xác nhận phản ánh đang ở trạng thái chờ tiếp nhận");
        }
        User actor = findUserOrThrow(SecurityUtils.getCurrentUserId());
        ComplaintStatus oldStatus = complaint.getStatus();
        if (req != null && req.getPriority() != null) {
            complaint.setPriority(req.getPriority());
        }
        complaint.setStatus(ComplaintStatus.CONFIRMED);
        complaint = complaintRepository.save(complaint);

        String note = (req != null && req.getNote() != null && !req.getNote().isBlank())
                ? req.getNote().trim() : "Ban quản lý đã xác nhận tiếp nhận phản ánh";
        appendHistory(complaint, oldStatus, ComplaintStatus.CONFIRMED, actor, note);

        notifyComplaintResident(complaint, "Phản ánh đã được xác nhận",
                "Phản ánh " + complaint.getCode() + " đã được ban quản lý tiếp nhận.");
        activityLogService.log(actor.getId(), actor.getUsername(), "CONFIRM_COMPLAINT",
                "COMPLAINT", complaint.getId(), "Xác nhận phản ánh " + complaint.getCode());
        return toDto(complaint, true);
    }

    @Transactional
    public ComplaintDtos.ComplaintResponse rejectComplaint(Long id, ComplaintDtos.RejectComplaintRequest req) {
        Complaint complaint = findComplaintOrThrow(id);
        if (complaint.getStatus() != ComplaintStatus.PENDING && complaint.getStatus() != ComplaintStatus.CONFIRMED) {
            throw new BusinessException("Không thể từ chối phản ánh ở trạng thái hiện tại");
        }
        User actor = findUserOrThrow(SecurityUtils.getCurrentUserId());
        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(ComplaintStatus.REJECTED);
        complaint.setRejectionReason(req.getReason().trim());
        complaint = complaintRepository.save(complaint);

        appendHistory(complaint, oldStatus, ComplaintStatus.REJECTED, actor, "Từ chối: " + req.getReason().trim());
        notifyComplaintResident(complaint, "Phản ánh bị từ chối",
                "Phản ánh " + complaint.getCode() + " bị từ chối. Lý do: " + req.getReason().trim());
        activityLogService.log(actor.getId(), actor.getUsername(), "REJECT_COMPLAINT",
                "COMPLAINT", complaint.getId(), "Từ chối phản ánh " + complaint.getCode());
        return toDto(complaint, true);
    }

    @Transactional
    public ComplaintDtos.AssignmentDto assignTechnician(ComplaintDtos.AssignTechnicianRequest req) {
        Complaint complaint = complaintRepository.findByIdForUpdate(req.getComplaintId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phản ánh"));
        if (complaint.getStatus() != ComplaintStatus.CONFIRMED && complaint.getStatus() != ComplaintStatus.ASSIGNED) {
            throw new BusinessException("Phản ánh phải được xác nhận trước khi phân công kỹ thuật viên");
        }

        User actor = findUserOrThrow(SecurityUtils.getCurrentUserId());
        User technician = userRepository.findByIdWithRoles(req.getTechnicianId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên kỹ thuật"));
        boolean isTech = technician.getUserRoles().stream()
                .anyMatch(ur -> ur.getRole().getCode() == RoleCode.TECHNICIAN);
        if (!isTech || technician.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException("Người được phân công phải là nhân viên kỹ thuật đang hoạt động");
        }

        assignmentRepository.findByComplaintIdAndCurrentTrue(complaint.getId()).ifPresent(prev -> {
            prev.setCurrent(false);
            if (prev.getStatus() == AssignmentStatus.ASSIGNED || prev.getStatus() == AssignmentStatus.ACCEPTED) {
                prev.setStatus(AssignmentStatus.REASSIGNED);
            }
            assignmentRepository.save(prev);
        });

        ComplaintAssignment assignment = ComplaintAssignment.builder()
                .complaint(complaint)
                .technician(technician)
                .assignedBy(actor)
                .dueDate(req.getDueDate())
                .current(true)
                .status(AssignmentStatus.ASSIGNED)
                .note(req.getNote())
                .build();
        assignment = assignmentRepository.save(assignment);
        eventPublisher.publishEvent(new SyncChangeEvent("TECHNICIAN_TASKS", assignment.getId(), "UPSERT"));

        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        if (req.getDueDate() != null) {
            complaint.setDueDate(req.getDueDate());
        }
        complaintRepository.save(complaint);

        appendHistory(complaint, oldStatus, ComplaintStatus.ASSIGNED, actor,
                "Phân công cho kỹ thuật viên " + technician.getFullName());

        notificationService.notifyUser(technician,
                "Nhiệm vụ mới: " + complaint.getCode(),
                "Bạn được phân công xử lý sự cố tại căn hộ " + complaint.getApartment().getApartmentCode(),
                NotificationType.COMPLAINT, "COMPLAINT", complaint.getId());
        notifyComplaintResident(complaint, "Phản ánh đã được phân công xử lý",
                "Phản ánh " + complaint.getCode() + " đã được giao cho kỹ thuật viên " + technician.getFullName());

        activityLogService.log(actor.getId(), actor.getUsername(), "ASSIGN_COMPLAINT",
                "COMPLAINT", complaint.getId(), "Phân công " + complaint.getCode() + " cho " + technician.getUsername());
        return toAssignmentDto(assignment);
    }

    @Transactional(readOnly = true)
    public PageResponse<ComplaintDtos.AssignmentDto> getMyTechnicianTasks(boolean onlyCurrent,
                                                                          ComplaintStatus status,
                                                                          Pageable pageable) {
        Long techId = SecurityUtils.getCurrentUserId();
        Page<ComplaintAssignment> page = assignmentRepository.findTechnicianAssignments(techId, onlyCurrent, status, pageable);
        return PageResponse.from(page, this::toAssignmentDto);
    }

    @Transactional
    public ComplaintDtos.AssignmentDto acceptTask(Long assignmentId) {
        ComplaintAssignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhiệm vụ phân công"));
        Long techId = SecurityUtils.getCurrentUserId();
        if (!assignment.getTechnician().getId().equals(techId) || !assignment.isCurrent()) {
            throw new ForbiddenException("Bạn không có quyền tiếp nhận nhiệm vụ của người khác");
        }
        if (assignment.getAcceptedAt() == null) {
            assignment.setAcceptedAt(LocalDateTime.now());
            assignment.setStatus(AssignmentStatus.ACCEPTED);
            assignment = assignmentRepository.save(assignment);
        eventPublisher.publishEvent(new SyncChangeEvent("TECHNICIAN_TASKS", assignment.getId(), "UPSERT"));
        }
        return toAssignmentDto(assignment);
    }

    @Transactional
    public ComplaintDtos.AssignmentDto returnTask(Long assignmentId, String reason) {
        ComplaintAssignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhiệm vụ phân công"));
        Long techId = SecurityUtils.getCurrentUserId();
        if (!assignment.getTechnician().getId().equals(techId) || !assignment.isCurrent()) {
            throw new ForbiddenException("Bạn không có quyền trả lại nhiệm vụ của người khác");
        }
        Complaint complaint = complaintRepository.findByIdForUpdate(assignment.getComplaint().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phản ánh"));
        if (complaint.getStatus() != ComplaintStatus.ASSIGNED && complaint.getStatus() != ComplaintStatus.IN_PROGRESS) {
            throw new BusinessException("Chỉ có thể trả lại nhiệm vụ khi đang ở trạng thái ASSIGNED hoặc IN_PROGRESS");
        }

        String safeReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Kỹ thuật viên trả lại công việc cho Ban quản lý";
        assignment.setCurrent(false);
        assignment.setStatus(AssignmentStatus.RETURNED);
        assignment.setNote(safeReason);
        assignment = assignmentRepository.save(assignment);
        eventPublisher.publishEvent(new SyncChangeEvent("TECHNICIAN_TASKS", assignment.getId(), "UPSERT"));

        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(ComplaintStatus.CONFIRMED);
        complaintRepository.save(complaint);

        User tech = findUserOrThrow(techId);
        appendHistory(complaint, oldStatus, ComplaintStatus.CONFIRMED, tech, "Kỹ thuật viên trả việc: " + safeReason);

        for (User manager : userRepository.findActiveByRole(RoleCode.MANAGER)) {
            notificationService.notifyUser(manager,
                    "Kỹ thuật viên trả lại việc: " + complaint.getCode(),
                    tech.getFullName() + " đã trả lại sự cố " + complaint.getCode() + ". Lý do: " + safeReason,
                    NotificationType.COMPLAINT, "COMPLAINT", complaint.getId());
        }
        activityLogService.log(techId, tech.getUsername(), "RETURN_COMPLAINT_TASK",
                "COMPLAINT", complaint.getId(), "Trả lại phản ánh " + complaint.getCode() + ": " + safeReason);
        return toAssignmentDto(assignment);
    }

    @Transactional
    public ComplaintDtos.ComplaintResponse updateStatusByTechnician(Long complaintId,
                                                                    ComplaintDtos.UpdateComplaintStatusRequest req) {
        Complaint complaint = findComplaintOrThrow(complaintId);
        Long userId = SecurityUtils.getCurrentUserId();
        User tech = findUserOrThrow(userId);

        ComplaintAssignment currentAssignment = assignmentRepository.findByComplaintIdAndCurrentTrue(complaintId)
                .orElseThrow(() -> new ForbiddenException("Phản ánh chưa được phân công cho kỹ thuật viên"));
        if (!currentAssignment.getTechnician().getId().equals(userId)) {
            throw new ForbiddenException("Bạn không có quyền sửa công việc của nhân viên kỹ thuật khác");
        }

        ComplaintStatus currentStatus = complaint.getStatus();
        ComplaintStatus nextStatus = req.getStatus();
        Set<ComplaintStatus> allowed = TECHNICIAN_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowed.contains(nextStatus)) {
            throw new BusinessException("Không thể chuyển trạng thái từ " + currentStatus + " sang " + nextStatus);
        }

        if (currentAssignment.getAcceptedAt() == null) {
            currentAssignment.setAcceptedAt(LocalDateTime.now());
        }
        if (nextStatus == ComplaintStatus.RESOLVED) {
            currentAssignment.setStatus(AssignmentStatus.COMPLETED);
            complaint.setResolvedAt(LocalDateTime.now());
            complaint.setResolutionSummary(req.getResolutionSummary() != null
                    ? req.getResolutionSummary().trim()
                    : req.getNote());
        } else {
            currentAssignment.setStatus(AssignmentStatus.ACCEPTED);
        }
        assignmentRepository.save(currentAssignment);

        complaint.setStatus(nextStatus);
        complaint = complaintRepository.save(complaint);

        saveAttachments(complaint, tech, req.getAttachments(), AttachmentStage.AFTER_FIX);
        String note = (req.getNote() != null && !req.getNote().isBlank())
                ? req.getNote().trim()
                : "Kỹ thuật viên cập nhật trạng thái sang " + nextStatus;
        appendHistory(complaint, currentStatus, nextStatus, tech, note);

        notifyComplaintResident(complaint, "Cập nhật tiến độ phản ánh " + complaint.getCode(),
                "Trạng thái phản ánh đã chuyển sang: " + nextStatus.name());
        if (nextStatus == ComplaintStatus.RESOLVED) {
            for (User manager : userRepository.findActiveByRole(RoleCode.MANAGER)) {
                notificationService.notifyUser(manager,
                        "Phản ánh đã xử lý: " + complaint.getCode(),
                        "Kỹ thuật viên " + tech.getFullName() + " đã báo cáo hoàn thành, chờ kiểm tra.",
                        NotificationType.COMPLAINT, "COMPLAINT", complaint.getId());
            }
        }

        activityLogService.log(userId, tech.getUsername(), "UPDATE_COMPLAINT_STATUS",
                "COMPLAINT", complaint.getId(), currentStatus + " -> " + nextStatus);
        return toDto(complaint, true);
    }

    @Transactional
    public ComplaintDtos.ComplaintResponse closeComplaint(Long id, String note) {
        Complaint complaint = findComplaintOrThrow(id);
        if (complaint.getStatus() != ComplaintStatus.RESOLVED) {
            throw new BusinessException("Chỉ có thể đóng phản ánh sau khi kỹ thuật viên đã xử lý xong (RESOLVED)");
        }
        User actor = findUserOrThrow(SecurityUtils.getCurrentUserId());
        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(ComplaintStatus.CLOSED);
        complaint.setClosedAt(LocalDateTime.now());
        complaint = complaintRepository.save(complaint);

        appendHistory(complaint, oldStatus, ComplaintStatus.CLOSED, actor,
                (note != null && !note.isBlank()) ? note.trim() : "Ban quản lý nghiệm thu và đóng phản ánh");
        notifyComplaintResident(complaint, "Phản ánh đã hoàn tất và đóng",
                "Phản ánh " + complaint.getCode() + " đã được đóng. Bạn có thể gửi đánh giá chất lượng xử lý.");
        activityLogService.log(actor.getId(), actor.getUsername(), "CLOSE_COMPLAINT",
                "COMPLAINT", complaint.getId(), "Đóng phản ánh " + complaint.getCode());
        return toDto(complaint, true);
    }

    @Transactional
    public ComplaintDtos.ComplaintResponse reopenComplaint(Long id, ComplaintDtos.ReopenComplaintRequest req) {
        Complaint complaint = findComplaintOrThrow(id);
        if (complaint.getStatus() != ComplaintStatus.RESOLVED) {
            throw new BusinessException("Chỉ có thể yêu cầu xử lý lại khi phản ánh đang ở trạng thái RESOLVED");
        }
        User actor = findUserOrThrow(SecurityUtils.getCurrentUserId());
        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(ComplaintStatus.IN_PROGRESS);
        complaint.setResolvedAt(null);
        final Complaint updatedComplaint = complaintRepository.save(complaint);

        assignmentRepository.findByComplaintIdAndCurrentTrue(id).ifPresent(assign -> {
            assign.setStatus(AssignmentStatus.ACCEPTED);
            assignmentRepository.save(assign);
            notificationService.notifyUser(assign.getTechnician(),
                    "Yêu cầu xử lý lại: " + updatedComplaint.getCode(),
                    "Ban quản lý yêu cầu xử lý lại: " + req.getNote(),
                    NotificationType.COMPLAINT, "COMPLAINT", updatedComplaint.getId());
        });

        appendHistory(updatedComplaint, oldStatus, ComplaintStatus.IN_PROGRESS, actor,
                "Yêu cầu xử lý lại: " + req.getNote().trim());
        notifyComplaintResident(updatedComplaint, "Phản ánh đang được xử lý lại",
                "Ban quản lý đã yêu cầu kiểm tra và xử lý lại phản ánh " + updatedComplaint.getCode());
        return toDto(updatedComplaint, true);
    }

    @Transactional
    public ComplaintDtos.CommentDto addComment(ComplaintDtos.CreateCommentRequest req) {
        Complaint complaint = findComplaintOrThrow(req.getComplaintId());
        enforceReadAccess(complaint);
        User user = findUserOrThrow(SecurityUtils.getCurrentUserId());

        ComplaintComment comment = ComplaintComment.builder()
                .complaint(complaint)
                .user(user)
                .content(req.getContent().trim())
                .build();
        comment = commentRepository.save(comment);
        return toCommentDto(comment);
    }

    @Transactional
    public ComplaintDtos.RatingDto submitRating(ComplaintDtos.CreateRatingRequest req) {
        Complaint complaint = findComplaintOrThrow(req.getComplaintId());
        Long userId = SecurityUtils.getCurrentUserId();
        Resident resident = buildingService.getResidentByUserIdOrThrow(userId);
        if (!complaint.getResident().getId().equals(resident.getId())) {
            throw new ForbiddenException("Chỉ cư dân gửi phản ánh mới có quyền đánh giá");
        }
        if (complaint.getStatus() != ComplaintStatus.RESOLVED && complaint.getStatus() != ComplaintStatus.CLOSED) {
            throw new BusinessException("Chỉ được đánh giá khi phản ánh đã được xử lý xong");
        }
        if (ratingRepository.existsByComplaintId(complaint.getId())) {
            throw new ConflictException("Phản ánh này đã được đánh giá trước đó");
        }

        ComplaintRating rating = ComplaintRating.builder()
                .complaint(complaint)
                .resident(resident)
                .rating(req.getRating())
                .feedback(req.getFeedback())
                .build();
        rating = ratingRepository.save(rating);
        return toRatingDto(rating);
    }

    @Transactional
    public ComplaintDtos.AttachmentDto addAttachment(Long complaintId, ComplaintDtos.AttachmentInput input) {
        Complaint complaint = findComplaintOrThrow(complaintId);
        enforceReadAccess(complaint);
        User user = findUserOrThrow(SecurityUtils.getCurrentUserId());
        ComplaintAttachment saved = attachmentRepository.save(ComplaintAttachment.builder()
                .complaint(complaint)
                .uploadedBy(user)
                .attachmentStage(input.getAttachmentStage() != null ? input.getAttachmentStage() : AttachmentStage.REPORT)
                .fileUrl(input.getFileUrl())
                .fileName(input.getFileName())
                .fileType(input.getFileType())
                .fileSize(input.getFileSize())
                .build());
        return toAttachmentDto(saved);
    }

    // --- Access Control & Helpers ---

    private void enforceReadAccess(Complaint complaint) {
        if (SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER)) {
            return;
        }
        Long userId = SecurityUtils.getCurrentUserId();
        if (SecurityUtils.hasRole(RoleCode.TECHNICIAN)) {
            boolean assigned = assignmentRepository.findByComplaintIdOrderByAssignedAtDesc(complaint.getId()).stream()
                    .anyMatch(a -> a.getTechnician().getId().equals(userId));
            if (assigned) {
                return;
            }
        }
        if (SecurityUtils.hasRole(RoleCode.RESIDENT)) {
            Resident resident = buildingService.getResidentByUserIdOrThrow(userId);
            if (complaint.getResident().getId().equals(resident.getId())) {
                return;
            }
            List<Long> aptIds = buildingService.getResidentActiveApartmentIds(userId);
            if (aptIds.contains(complaint.getApartment().getId())) {
                return;
            }
        }
        throw new ForbiddenException("Bạn không có quyền xem phản ánh của người khác");
    }

    private boolean isResidentOnly() {
        return SecurityUtils.hasRole(RoleCode.RESIDENT)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.TECHNICIAN);
    }

    private void saveAttachments(Complaint complaint, User uploader,
                                 List<ComplaintDtos.AttachmentInput> inputs, AttachmentStage defaultStage) {
        if (inputs == null || inputs.isEmpty()) {
            return;
        }
        for (ComplaintDtos.AttachmentInput input : inputs) {
            attachmentRepository.save(ComplaintAttachment.builder()
                    .complaint(complaint)
                    .uploadedBy(uploader)
                    .attachmentStage(input.getAttachmentStage() != null ? input.getAttachmentStage() : defaultStage)
                    .fileUrl(input.getFileUrl())
                    .fileName(input.getFileName())
                    .fileType(input.getFileType())
                    .fileSize(input.getFileSize())
                    .build());
        }
    }

    private void appendHistory(Complaint complaint, ComplaintStatus from, ComplaintStatus to, User actor, String note) {
        statusHistoryRepository.save(ComplaintStatusHistory.builder()
                .complaint(complaint)
                .fromStatus(from)
                .toStatus(to)
                .changedBy(actor)
                .note(note)
                .build());
        eventPublisher.publishEvent(new SyncChangeEvent("COMPLAINTS", complaint.getId(), "UPSERT"));
    }

    private void notifyComplaintResident(Complaint complaint, String title, String content) {
        if (complaint.getResident().getUser() != null) {
            notificationService.notifyUser(complaint.getResident().getUser(), title, content,
                    NotificationType.COMPLAINT, "COMPLAINT", complaint.getId());
        }
    }

    private Complaint findComplaintOrThrow(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phản ánh"));
    }

    private User findUserOrThrow(Long id) {
        return userRepository.findByIdWithRoles(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
    }

    private String generateComplaintCode() {
        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd"));
        String randPart = UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        return "PA-" + datePart + "-" + randPart;
    }

    private ComplaintDtos.ComplaintResponse toDto(Complaint c, boolean includeDetails) {
        ComplaintAssignment currentAssign = assignmentRepository.findByComplaintIdAndCurrentTrue(c.getId()).orElse(null);

        ComplaintDtos.ComplaintResponse.ComplaintResponseBuilder builder = ComplaintDtos.ComplaintResponse.builder()
                .id(c.getId())
                .code(c.getCode())
                .apartmentId(c.getApartment().getId())
                .apartmentCode(c.getApartment().getApartmentCode())
                .residentId(c.getResident().getId())
                .residentName(c.getResident().getFullName())
                .residentPhone(c.getResident().getPhone())
                .categoryId(c.getCategory().getId())
                .categoryCode(c.getCategory().getCode())
                .categoryName(c.getCategory().getName())
                .title(c.getTitle())
                .description(c.getDescription())
                .locationDetail(c.getLocationDetail())
                .priority(c.getPriority())
                .status(c.getStatus())
                .rejectionReason(c.getRejectionReason())
                .resolutionSummary(c.getResolutionSummary())
                .aiSummary(c.getAiSummary())
                .aiSuggestedPriority(c.getAiSuggestedPriority())
                .aiSuggestedCategoryCode(c.getAiSuggestedCategoryCode())
                .dueDate(c.getDueDate())
                .resolvedAt(c.getResolvedAt())
                .closedAt(c.getClosedAt())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .currentTechnicianId(currentAssign != null ? currentAssign.getTechnician().getId() : null)
                .currentTechnicianName(currentAssign != null ? currentAssign.getTechnician().getFullName() : null)
                .hvacEquipmentId(c.getHvacEquipment() != null ? c.getHvacEquipment().getId() : null)
                .hvacEquipmentCode(c.getHvacEquipment() != null ? c.getHvacEquipment().getEquipmentCode() : null)
                .hvacEquipmentName(c.getHvacEquipment() != null ? c.getHvacEquipment().getName() : null);

        if (includeDetails) {
            builder.attachments(attachmentRepository.findByComplaintIdOrderByCreatedAtAsc(c.getId()).stream()
                    .map(this::toAttachmentDto).toList());
            builder.assignments(assignmentRepository.findByComplaintIdOrderByAssignedAtDesc(c.getId()).stream()
                    .map(this::toAssignmentDto).toList());
            builder.comments(commentRepository.findByComplaintIdWithUser(c.getId()).stream()
                    .map(this::toCommentDto).toList());
            builder.statusHistory(statusHistoryRepository.findByComplaintIdWithUser(c.getId()).stream()
                    .map(this::toHistoryDto).toList());
            builder.rating(ratingRepository.findByComplaintId(c.getId())
                    .map(this::toRatingDto).orElse(null));
        }

        return builder.build();
    }

    private ComplaintDtos.AttachmentDto toAttachmentDto(ComplaintAttachment a) {
        return ComplaintDtos.AttachmentDto.builder()
                .id(a.getId())
                .attachmentStage(a.getAttachmentStage())
                .fileUrl(a.getFileUrl())
                .fileName(a.getFileName())
                .fileType(a.getFileType())
                .fileSize(a.getFileSize())
                .uploadedByName(a.getUploadedBy().getFullName())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private ComplaintDtos.AssignmentDto toAssignmentDto(ComplaintAssignment a) {
        return ComplaintDtos.AssignmentDto.builder()
                .id(a.getId())
                .complaintId(a.getComplaint().getId())
                .complaintCode(a.getComplaint().getCode())
                .complaintTitle(a.getComplaint().getTitle())
                .apartmentCode(a.getComplaint().getApartment().getApartmentCode())
                .categoryName(a.getComplaint().getCategory().getName())
                .complaintStatus(a.getComplaint().getStatus())
                .complaintPriority(a.getComplaint().getPriority())
                .technicianId(a.getTechnician().getId())
                .technicianName(a.getTechnician().getFullName())
                .assignedByName(a.getAssignedBy().getFullName())
                .assignedAt(a.getAssignedAt())
                .acceptedAt(a.getAcceptedAt())
                .dueDate(a.getDueDate())
                .current(a.isCurrent())
                .status(a.getStatus())
                .note(a.getNote())
                .build();
    }

    private ComplaintDtos.CommentDto toCommentDto(ComplaintComment c) {
        List<String> roles = c.getUser().getUserRoles().stream()
                .map(ur -> ur.getRole().getCode().name()).toList();
        return ComplaintDtos.CommentDto.builder()
                .id(c.getId())
                .userId(c.getUser().getId())
                .userName(c.getUser().getFullName())
                .userRoles(roles)
                .content(c.getContent())
                .createdAt(c.getCreatedAt())
                .build();
    }

    private ComplaintDtos.StatusHistoryDto toHistoryDto(ComplaintStatusHistory h) {
        return ComplaintDtos.StatusHistoryDto.builder()
                .id(h.getId())
                .fromStatus(h.getFromStatus())
                .toStatus(h.getToStatus())
                .changedById(h.getChangedBy().getId())
                .changedByName(h.getChangedBy().getFullName())
                .note(h.getNote())
                .createdAt(h.getCreatedAt())
                .build();
    }

    private ComplaintDtos.RatingDto toRatingDto(ComplaintRating r) {
        return ComplaintDtos.RatingDto.builder()
                .id(r.getId())
                .rating(r.getRating())
                .feedback(r.getFeedback())
                .residentName(r.getResident().getFullName())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
