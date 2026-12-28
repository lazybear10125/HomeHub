package com.buildingcare.service;

import com.buildingcare.dto.technician.TechnicianWorkforceDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TechnicianWorkforceService {

    private final UserRepository userRepository;
    private final TechnicianTeamRepository teamRepository;
    private final TechnicianProfileRepository profileRepository;
    private final WorkOrderParticipantRepository participantRepository;
    private final WorkOrderAssignmentLogRepository assignmentLogRepository;
    private final ComplaintRepository complaintRepository;
    private final ComplaintAssignmentRepository complaintAssignmentRepository;
    private final InspectionRequestRepository inspectionRequestRepository;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    @Transactional
    public TechnicianWorkforceDtos.TeamOverviewResponse getTeamOverview() {
        List<User> techUsers = userRepository.findActiveByRole(RoleCode.TECHNICIAN);
        Map<Long, TechnicianProfile> profileMap = profileRepository.findAllWithUserAndTeam().stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));

        List<TechnicianTeam> teams = teamRepository.findByActiveTrueOrderByNameAsc();
        Map<Long, Integer> teamMemberCounts = new HashMap<>();

        List<TechnicianWorkforceDtos.TechnicianSummaryDto> summaries = new ArrayList<>();
        long availableCount = 0;
        long unavailableCount = 0;
        long totalActiveTasks = 0;
        long overdueTasksCount = 0;
        long pendingInspectionCount = 0;

        int seq = 1;
        for (User u : techUsers) {
            TechnicianProfile profile = profileMap.get(u.getId());
            if (profile == null) {
                profile = ensureDefaultProfile(u, seq);
            }
            seq++;

            if (profile.getTeam() != null) {
                teamMemberCounts.merge(profile.getTeam().getId(), 1, Integer::sum);
            }

            TechnicianWorkforceDtos.KanbanBoardResponse board = buildKanbanForTechnician(u.getId());
            long active = board.getPendingAcceptanceCount() + board.getInProgressCount() + board.getPendingInspectionCount();
            boolean overloaded = active >= profile.getMaxConcurrentTasks() || board.getOverdueCount() >= 2;
            String warning = buildWorkloadWarning(profile, active, board.getOverdueCount());

            if (profile.getWorkStatus() == TechnicianWorkStatus.AVAILABLE
                    || profile.getWorkStatus() == TechnicianWorkStatus.BUSY) {
                availableCount++;
            } else {
                unavailableCount++;
            }
            totalActiveTasks += active;
            overdueTasksCount += board.getOverdueCount();
            pendingInspectionCount += board.getPendingInspectionCount();

            summaries.add(TechnicianWorkforceDtos.TechnicianSummaryDto.builder()
                    .userId(u.getId())
                    .employeeCode(profile.getEmployeeCode())
                    .fullName(u.getFullName())
                    .username(u.getUsername())
                    .phone(u.getPhone())
                    .email(u.getEmail())
                    .primarySpecialty(profile.getPrimarySpecialty())
                    .skills(parseCsv(profile.getSkillsCsv()))
                    .teamId(profile.getTeam() != null ? profile.getTeam().getId() : null)
                    .teamName(profile.getTeam() != null ? profile.getTeam().getName() : null)
                    .workStatus(profile.getWorkStatus())
                    .shift(profile.getShift())
                    .maxConcurrentTasks(profile.getMaxConcurrentTasks())
                    .pendingAcceptanceCount(board.getPendingAcceptanceCount())
                    .inProgressCount(board.getInProgressCount())
                    .pendingInspectionCount(board.getPendingInspectionCount())
                    .completedCount(board.getCompletedCount())
                    .overdueCount(board.getOverdueCount())
                    .activeTaskCount(active)
                    .overloaded(overloaded)
                    .workloadWarning(warning)
                    .build());
        }

        long unassigned = complaintRepository.countByStatus(ComplaintStatus.PENDING)
                + complaintRepository.countByStatus(ComplaintStatus.CONFIRMED);

        List<TechnicianWorkforceDtos.TeamDto> teamDtos = teams.stream()
                .map(t -> TechnicianWorkforceDtos.TeamDto.builder()
                        .id(t.getId())
                        .code(t.getCode())
                        .name(t.getName())
                        .specialty(t.getSpecialty())
                        .description(t.getDescription())
                        .leadTechnicianId(t.getLeadTechnician() != null ? t.getLeadTechnician().getId() : null)
                        .leadTechnicianName(t.getLeadTechnician() != null ? t.getLeadTechnician().getFullName() : null)
                        .memberCount(teamMemberCounts.getOrDefault(t.getId(), 0))
                        .build())
                .toList();

        return TechnicianWorkforceDtos.TeamOverviewResponse.builder()
                .totalTechnicians(summaries.size())
                .availableCount(availableCount)
                .unavailableCount(unavailableCount)
                .totalActiveTasks(totalActiveTasks)
                .unassignedComplaintsCount(unassigned)
                .overdueTasksCount(overdueTasksCount)
                .pendingInspectionCount(pendingInspectionCount)
                .technicians(summaries)
                .teams(teamDtos)
                .build();
    }

    @Transactional(readOnly = true)
    public List<TechnicianWorkforceDtos.TeamDto> listTeams() {
        Map<Long, TechnicianProfile> profileMap = profileRepository.findAllWithUserAndTeam().stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));
        Map<Long, Integer> counts = new HashMap<>();
        for (TechnicianProfile p : profileMap.values()) {
            if (p.getTeam() != null) {
                counts.merge(p.getTeam().getId(), 1, Integer::sum);
            }
        }
        return teamRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(t -> TechnicianWorkforceDtos.TeamDto.builder()
                        .id(t.getId())
                        .code(t.getCode())
                        .name(t.getName())
                        .specialty(t.getSpecialty())
                        .description(t.getDescription())
                        .leadTechnicianId(t.getLeadTechnician() != null ? t.getLeadTechnician().getId() : null)
                        .leadTechnicianName(t.getLeadTechnician() != null ? t.getLeadTechnician().getFullName() : null)
                        .memberCount(counts.getOrDefault(t.getId(), 0))
                        .build())
                .toList();
    }

    @Transactional
    public TechnicianWorkforceDtos.TechnicianSummaryDto updateProfile(
            Long technicianUserId,
            TechnicianWorkforceDtos.UpdateTechnicianProfileRequest req) {
        User tech = findTechnicianUserOrThrow(technicianUserId);
        TechnicianProfile profile = profileRepository.findByUserId(technicianUserId)
                .orElseGet(() -> ensureDefaultProfile(tech, (int) profileRepository.count() + 1));

        profile.setPrimarySpecialty(req.getPrimarySpecialty());
        profile.setWorkStatus(req.getWorkStatus());
        profile.setShift(req.getShift());
        profile.setMaxConcurrentTasks(req.getMaxConcurrentTasks());
        profile.setNote(trimOrNull(req.getNote()));
        if (req.getSkills() != null) {
            profile.setSkillsCsv(req.getSkills().stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .collect(Collectors.joining(",")));
        }
        if (req.getTeamId() != null) {
            profile.setTeam(teamRepository.findById(req.getTeamId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhóm kỹ thuật")));
        } else {
            profile.setTeam(null);
        }
        profileRepository.save(profile);

        TechnicianWorkforceDtos.KanbanBoardResponse board = buildKanbanForTechnician(tech.getId());
        long active = board.getPendingAcceptanceCount() + board.getInProgressCount() + board.getPendingInspectionCount();
        return TechnicianWorkforceDtos.TechnicianSummaryDto.builder()
                .userId(tech.getId())
                .employeeCode(profile.getEmployeeCode())
                .fullName(tech.getFullName())
                .username(tech.getUsername())
                .phone(tech.getPhone())
                .email(tech.getEmail())
                .primarySpecialty(profile.getPrimarySpecialty())
                .skills(parseCsv(profile.getSkillsCsv()))
                .teamId(profile.getTeam() != null ? profile.getTeam().getId() : null)
                .teamName(profile.getTeam() != null ? profile.getTeam().getName() : null)
                .workStatus(profile.getWorkStatus())
                .shift(profile.getShift())
                .maxConcurrentTasks(profile.getMaxConcurrentTasks())
                .pendingAcceptanceCount(board.getPendingAcceptanceCount())
                .inProgressCount(board.getInProgressCount())
                .pendingInspectionCount(board.getPendingInspectionCount())
                .completedCount(board.getCompletedCount())
                .overdueCount(board.getOverdueCount())
                .activeTaskCount(active)
                .overloaded(active >= profile.getMaxConcurrentTasks() || board.getOverdueCount() >= 2)
                .workloadWarning(buildWorkloadWarning(profile, active, board.getOverdueCount()))
                .build();
    }

    @Transactional(readOnly = true)
    public TechnicianWorkforceDtos.RecommendationResponse recommendTechnicians(
            TechnicianWorkforceDtos.RecommendTechniciansRequest req) {
        TechnicianWorkforceDtos.TeamOverviewResponse overview = getTeamOverview();
        List<TechnicianWorkforceDtos.TechnicianRecommendationDto> candidates = new ArrayList<>();
        List<String> globalWarnings = new ArrayList<>();

        long availableMatchingSpecialty = 0;
        for (TechnicianWorkforceDtos.TechnicianSummaryDto t : overview.getTechnicians()) {
            if (req.getTeamId() != null && !Objects.equals(t.getTeamId(), req.getTeamId())) {
                continue;
            }
            int skillScore = computeSkillScore(t, req.getRequiredSpecialty());
            int workloadScore = computeWorkloadScore(t, req.getPriority());
            int availabilityScore = computeAvailabilityScore(t.getWorkStatus());
            int deadlineScore = computeDeadlineScore(t.getOverdueCount());
            int totalScore = skillScore + workloadScore + availabilityScore + deadlineScore;

            List<String> warnings = new ArrayList<>();
            if (t.getWorkStatus() == TechnicianWorkStatus.ON_LEAVE || t.getWorkStatus() == TechnicianWorkStatus.SUSPENDED) {
                warnings.add("Nhân viên đang " + (t.getWorkStatus() == TechnicianWorkStatus.ON_LEAVE ? "nghỉ phép" : "tạm ngừng nhận việc"));
            } else if (req.getRequiredSpecialty() == null || t.getPrimarySpecialty() == req.getRequiredSpecialty()) {
                availableMatchingSpecialty++;
            }
            if (t.isOverloaded()) {
                warnings.add("Đang phụ trách nhiều việc (" + t.getActiveTaskCount() + "/" + t.getMaxConcurrentTasks() + ")");
            }
            if (t.getOverdueCount() > 0) {
                warnings.add("Đang có " + t.getOverdueCount() + " công việc quá hạn");
            }
            if (req.getRequiredSpecialty() != null && skillScore < 25) {
                warnings.add("Chuyên môn chính chưa khớp hoàn toàn với yêu cầu");
            }

            boolean recommended = totalScore >= 65
                    && t.getWorkStatus() != TechnicianWorkStatus.ON_LEAVE
                    && t.getWorkStatus() != TechnicianWorkStatus.SUSPENDED;

            candidates.add(TechnicianWorkforceDtos.TechnicianRecommendationDto.builder()
                    .userId(t.getUserId())
                    .employeeCode(t.getEmployeeCode())
                    .fullName(t.getFullName())
                    .primarySpecialty(t.getPrimarySpecialty())
                    .skills(t.getSkills())
                    .teamName(t.getTeamName())
                    .workStatus(t.getWorkStatus())
                    .shift(t.getShift())
                    .activeTaskCount(t.getActiveTaskCount())
                    .overdueCount(t.getOverdueCount())
                    .totalScore(totalScore)
                    .skillScore(skillScore)
                    .workloadScore(workloadScore)
                    .availabilityScore(availabilityScore)
                    .deadlineScore(deadlineScore)
                    .warnings(warnings)
                    .recommended(recommended)
                    .build());
        }

        candidates.sort(Comparator
                .comparing(TechnicianWorkforceDtos.TechnicianRecommendationDto::isRecommended, Comparator.reverseOrder())
                .thenComparing(TechnicianWorkforceDtos.TechnicianRecommendationDto::getTotalScore, Comparator.reverseOrder())
                .thenComparingLong(TechnicianWorkforceDtos.TechnicianRecommendationDto::getActiveTaskCount));

        if (req.getRequiredSpecialty() != null && availableMatchingSpecialty == 0) {
            globalWarnings.add("Chưa có kỹ thuật viên sẵn sàng thuộc chuyên môn " + req.getRequiredSpecialty() + "; Manager có thể chọn kỹ thuật viên đa kỹ năng hoặc hỗ trợ.");
        }

        return TechnicianWorkforceDtos.RecommendationResponse.builder()
                .candidates(candidates)
                .globalWarnings(globalWarnings)
                .build();
    }

    @Transactional
    public List<TechnicianWorkforceDtos.AssignmentLogDto> assignWorkOrder(
            TechnicianWorkforceDtos.AssignWorkOrderRequest req) {
        User manager = getCurrentUser();
        Complaint complaint = complaintRepository.findById(req.getComplaintId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phản ánh / công việc"));
        User primaryTech = findTechnicianUserOrThrow(req.getPrimaryTechnicianId());

        TechnicianTeam team = req.getTeamId() != null
                ? teamRepository.findById(req.getTeamId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhóm kỹ thuật"))
                : null;

        if (req.getPriority() != null) {
            complaint.setPriority(req.getPriority());
        }
        if (complaint.getStatus() == ComplaintStatus.PENDING || complaint.getStatus() == ComplaintStatus.CONFIRMED) {
            complaint.setStatus(ComplaintStatus.ASSIGNED);
        }
        complaintRepository.save(complaint);

        // Keep ComplaintAssignment synchronized for backward compatibility
        Optional<ComplaintAssignment> prevCurrent = complaintAssignmentRepository.findByComplaintIdAndCurrentTrue(complaint.getId());
        boolean isReassign = prevCurrent.isPresent() && !prevCurrent.get().getTechnician().getId().equals(primaryTech.getId());
        if (prevCurrent.isPresent()) {
            ComplaintAssignment old = prevCurrent.get();
            old.setCurrent(false);
            complaintAssignmentRepository.save(old);
        }
        complaintAssignmentRepository.save(ComplaintAssignment.builder()
                .complaint(complaint)
                .technician(primaryTech)
                .assignedBy(manager)
                .dueDate(req.getDueDate())
                .current(true)
                .status(AssignmentStatus.ASSIGNED)
                .note(trimOrNull(req.getNote()))
                .build());

        // Deactivate old participants not in the new assignment
        Set<Long> targetTechIds = new LinkedHashSet<>();
        targetTechIds.add(primaryTech.getId());
        if (req.getSupportTechnicianIds() != null) {
            for (Long sid : req.getSupportTechnicianIds()) {
                if (sid != null) targetTechIds.add(sid);
            }
        }

        List<WorkOrderParticipant> existingParts = participantRepository.findActiveByComplaintId(complaint.getId());
        for (WorkOrderParticipant ep : existingParts) {
            if (!targetTechIds.contains(ep.getTechnician().getId())) {
                ep.setActive(false);
                participantRepository.save(ep);
                assignmentLogRepository.save(WorkOrderAssignmentLog.builder()
                        .complaint(complaint)
                        .technician(ep.getTechnician())
                        .team(team)
                        .primaryAssignee(false)
                        .action("REMOVED")
                        .assignedBy(manager)
                        .note("Thay đổi phân công bởi " + manager.getFullName())
                        .build());
            }
        }

        for (Long techId : targetTechIds) {
            User t = techId.equals(primaryTech.getId()) ? primaryTech : findTechnicianUserOrThrow(techId);
            boolean isPrimary = techId.equals(primaryTech.getId());
            WorkOrderParticipant part = participantRepository.findByComplaintIdAndTechnicianId(complaint.getId(), techId)
                    .orElseGet(() -> WorkOrderParticipant.builder()
                            .complaint(complaint)
                            .technician(t)
                            .assignedBy(manager)
                            .build());
            part.setPrimaryAssignee(isPrimary);
            part.setActive(true);
            part.setAssignedBy(manager);
            participantRepository.save(part);

            assignmentLogRepository.save(WorkOrderAssignmentLog.builder()
                    .complaint(complaint)
                    .technician(t)
                    .team(team)
                    .primaryAssignee(isPrimary)
                    .action(isPrimary ? (isReassign ? "REASSIGNED" : "ASSIGNED") : "ADDED_SUPPORT")
                    .assignedBy(manager)
                    .note(trimOrNull(req.getNote()))
                    .build());

            notificationService.notifyUser(
                    t,
                    (isPrimary ? "Phân công phụ trách chính: " : "Phân công phối hợp xử lý: ") + complaint.getTitle(),
                    manager.getFullName() + " đã phân công bạn xử lý công việc '" + complaint.getTitle() + "'."
                            + (req.getNote() != null && !req.getNote().isBlank() ? " Ghi chú: " + req.getNote() : ""),
                    NotificationType.COMPLAINT,
                    "COMPLAINT",
                    complaint.getId()
            );
        }

        activityLogService.log(manager.getId(), manager.getUsername(), "WORK_ORDER_ASSIGN", "COMPLAINT",
                complaint.getId(), "Phân công " + targetTechIds.size() + " kỹ thuật viên cho công việc #" + complaint.getId());

        return getAssignmentLogs(complaint.getId());
    }

    @Transactional(readOnly = true)
    public List<TechnicianWorkforceDtos.AssignmentLogDto> getAssignmentLogs(Long complaintId) {
        return assignmentLogRepository.findByComplaintIdOrderByCreatedAtDesc(complaintId).stream()
                .map(l -> TechnicianWorkforceDtos.AssignmentLogDto.builder()
                        .id(l.getId())
                        .technicianName(l.getTechnician().getFullName())
                        .teamName(l.getTeam() != null ? l.getTeam().getName() : null)
                        .primaryAssignee(l.isPrimaryAssignee())
                        .action(l.getAction())
                        .assignedByName(l.getAssignedBy().getFullName())
                        .note(l.getNote())
                        .createdAt(l.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public TechnicianWorkforceDtos.KanbanBoardResponse getKanbanBoard(Long requestedTechnicianId) {
        Long targetTechId = isTechnicianOnly()
                ? SecurityUtils.getCurrentUserId()
                : (requestedTechnicianId != null ? requestedTechnicianId : SecurityUtils.getCurrentUserId());
        return buildKanbanForTechnician(targetTechId);
    }

    @Transactional
    public TechnicianWorkforceDtos.KanbanItemDto updateKanbanStage(
            String sourceType,
            Long sourceId,
            TechnicianWorkforceDtos.UpdateKanbanStageRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        User actor = getCurrentUser();

        if ("COMPLAINT".equalsIgnoreCase(sourceType)) {
            Complaint complaint = complaintRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy công việc"));

            WorkOrderParticipant participant = participantRepository.findByComplaintIdAndTechnicianId(sourceId, userId)
                    .filter(WorkOrderParticipant::isActive)
                    .orElse(null);
            ComplaintAssignment currentAssign = complaintAssignmentRepository.findByComplaintIdAndCurrentTrue(sourceId)
                    .orElse(null);
            boolean isAssignedTech = participant != null
                    || (currentAssign != null && currentAssign.getTechnician().getId().equals(userId));
            if (isTechnicianOnly() && !isAssignedTech) {
                throw new ForbiddenException("Bạn không có quyền cập nhật công việc không được phân công cho mình");
            }

            TechnicianTaskStage currentStage = mapComplaintStage(complaint.getStatus());
            TechnicianTaskStage target = req.getTargetStage();

            if (isTechnicianOnly() && target == TechnicianTaskStage.COMPLETED) {
                throw new BusinessException("Kỹ thuật viên không thể tự chuyển thẳng công việc sang Hoàn thành khi chưa gửi kết quả nghiệm thu");
            }

            if (target == TechnicianTaskStage.IN_PROGRESS && currentStage == TechnicianTaskStage.PENDING_ACCEPTANCE) {
                complaint.setStatus(ComplaintStatus.IN_PROGRESS);
                if (currentAssign != null) {
                    currentAssign.setAcceptedAt(LocalDateTime.now());
                    currentAssign.setStatus(AssignmentStatus.ACCEPTED);
                    complaintAssignmentRepository.save(currentAssign);
                }
            } else if (target == TechnicianTaskStage.PENDING_INSPECTION
                    && (currentStage == TechnicianTaskStage.IN_PROGRESS || currentStage == TechnicianTaskStage.PENDING_ACCEPTANCE)) {
                complaint.setStatus(ComplaintStatus.WAITING_RESIDENT);
                if (currentAssign != null) {
                    currentAssign.setStatus(AssignmentStatus.COMPLETED);
                    complaintAssignmentRepository.save(currentAssign);
                }
                for (User mgr : userRepository.findActiveByRole(RoleCode.MANAGER)) {
                    notificationService.notifyUser(mgr,
                            "Công việc chờ nghiệm thu: " + complaint.getTitle(),
                            actor.getFullName() + " đã hoàn thành sửa chữa và gửi chờ nghiệm thu.",
                            NotificationType.COMPLAINT, "COMPLAINT", complaint.getId());
                }
            } else if (target != currentStage) {
                throw new BusinessException("Không thể chuyển trạng thái trực tiếp từ " + currentStage + " sang " + target);
            }

            complaintRepository.save(complaint);

            if (participant == null && currentAssign != null) {
                participant = WorkOrderParticipant.builder()
                        .complaint(complaint)
                        .technician(actor)
                        .primaryAssignee(true)
                        .active(true)
                        .assignedBy(currentAssign.getAssignedBy())
                        .build();
            }
            if (participant != null) {
                if (req.getInitialCondition() != null) participant.setInitialCondition(trimOrNull(req.getInitialCondition()));
                if (req.getRepairLog() != null) participant.setRepairLog(trimOrNull(req.getRepairLog()));
                if (req.getMaterialsUsed() != null) participant.setMaterialsUsed(trimOrNull(req.getMaterialsUsed()));
                if (req.getBeforeImageUrl() != null) participant.setBeforeImageUrl(trimOrNull(req.getBeforeImageUrl()));
                if (req.getAfterImageUrl() != null) participant.setAfterImageUrl(trimOrNull(req.getAfterImageUrl()));
                participantRepository.save(participant);
            }

            return toComplaintKanbanItem(complaint, currentAssign, participant, List.of());
        }

        if ("INSPECTION".equalsIgnoreCase(sourceType)) {
            InspectionRequest insp = inspectionRequestRepository.findByIdWithDetails(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu nghiệm thu"));
            if (isTechnicianOnly() && !insp.getAssignedTechnician().getId().equals(userId)) {
                throw new ForbiddenException("Bạn không có quyền thao tác yêu cầu nghiệm thu của người khác");
            }
            if (isTechnicianOnly() && req.getTargetStage() == TechnicianTaskStage.COMPLETED) {
                throw new BusinessException("Kỹ thuật viên không thể tự chuyển nghiệm thu sang Hoàn thành; cần Manager phê duyệt");
            }
            if (req.getTargetStage() == TechnicianTaskStage.IN_PROGRESS && insp.getStatus() == InspectionStatus.DRAFT) {
                insp.setStatus(InspectionStatus.INSPECTION_IN_PROGRESS);
                inspectionRequestRepository.save(insp);
            }
            return toInspectionKanbanItem(insp);
        }

        throw new BusinessException("Loại công việc Kanban không hợp lệ: " + sourceType);
    }

    private TechnicianWorkforceDtos.KanbanBoardResponse buildKanbanForTechnician(Long techId) {
        Map<Long, Complaint> complaintMap = new LinkedHashMap<>();
        Map<Long, WorkOrderParticipant> myPartMap = new HashMap<>();

        for (WorkOrderParticipant p : participantRepository.findActiveByTechnicianId(techId)) {
            complaintMap.put(p.getComplaint().getId(), p.getComplaint());
            myPartMap.put(p.getComplaint().getId(), p);
        }
        for (ComplaintAssignment ca : complaintAssignmentRepository.findTechnicianAssignments(techId, true, PageRequest.of(0, 100)).getContent()) {
            complaintMap.putIfAbsent(ca.getComplaint().getId(), ca.getComplaint());
        }

        List<TechnicianWorkforceDtos.KanbanItemDto> items = new ArrayList<>();
        for (Complaint c : complaintMap.values()) {
            ComplaintAssignment assign = complaintAssignmentRepository.findByComplaintIdAndCurrentTrue(c.getId()).orElse(null);
            List<WorkOrderParticipant> allParts = participantRepository.findActiveByComplaintId(c.getId());
            items.add(toComplaintKanbanItem(c, assign, myPartMap.get(c.getId()), allParts));
        }

        for (InspectionRequest insp : inspectionRequestRepository.search(null, null, null, null, null, techId, PageRequest.of(0, 100)).getContent()) {
            items.add(toInspectionKanbanItem(insp));
        }

        long pendingAcceptance = items.stream().filter(i -> i.getStage() == TechnicianTaskStage.PENDING_ACCEPTANCE).count();
        long inProgress = items.stream().filter(i -> i.getStage() == TechnicianTaskStage.IN_PROGRESS).count();
        long pendingInspection = items.stream().filter(i -> i.getStage() == TechnicianTaskStage.PENDING_INSPECTION).count();
        long completed = items.stream().filter(i -> i.getStage() == TechnicianTaskStage.COMPLETED).count();
        long overdue = items.stream().filter(TechnicianWorkforceDtos.KanbanItemDto::isOverdue).count();

        return TechnicianWorkforceDtos.KanbanBoardResponse.builder()
                .totalTasks(items.size())
                .pendingAcceptanceCount(pendingAcceptance)
                .inProgressCount(inProgress)
                .pendingInspectionCount(pendingInspection)
                .completedCount(completed)
                .overdueCount(overdue)
                .items(items)
                .build();
    }

    private TechnicianWorkforceDtos.KanbanItemDto toComplaintKanbanItem(
            Complaint c,
            ComplaintAssignment assign,
            WorkOrderParticipant myPart,
            List<WorkOrderParticipant> allParts) {
        TechnicianTaskStage stage = mapComplaintStage(c.getStatus());
        LocalDateTime dueDate = assign != null ? assign.getDueDate() : null;
        boolean overdue = stage != TechnicianTaskStage.COMPLETED && dueDate != null && dueDate.isBefore(LocalDateTime.now());
        List<String> names = allParts.stream().map(p -> p.getTechnician().getFullName()).distinct().toList();
        String primaryName = allParts.stream()
                .filter(WorkOrderParticipant::isPrimaryAssignee)
                .map(p -> p.getTechnician().getFullName())
                .findFirst()
                .orElse(assign != null ? assign.getTechnician().getFullName() : null);

        return TechnicianWorkforceDtos.KanbanItemDto.builder()
                .sourceType("COMPLAINT")
                .sourceId(c.getId())
                .assignmentId(assign != null ? assign.getId() : null)
                .code("PA-" + c.getId())
                .title(c.getTitle())
                .workTypeLabel(c.getCategory() != null ? c.getCategory().getName() : "Sự cố cư dân")
                .areaFloorLabel(c.getApartment() != null ? "Căn hộ " + c.getApartment().getApartmentCode() : "Khu vực chung")
                .assetLabel(null)
                .priority(c.getPriority())
                .dueDate(dueDate)
                .overdue(overdue)
                .assignedByName(assign != null && assign.getAssignedBy() != null ? assign.getAssignedBy().getFullName() : null)
                .primaryTechnicianName(primaryName)
                .participantNames(names)
                .stage(stage)
                .rawStatus(c.getStatus().name())
                .initialCondition(myPart != null ? myPart.getInitialCondition() : null)
                .repairLog(myPart != null ? myPart.getRepairLog() : null)
                .materialsUsed(myPart != null ? myPart.getMaterialsUsed() : null)
                .beforeImageUrl(myPart != null ? myPart.getBeforeImageUrl() : null)
                .afterImageUrl(myPart != null ? myPart.getAfterImageUrl() : null)
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private TechnicianWorkforceDtos.KanbanItemDto toInspectionKanbanItem(InspectionRequest r) {
        TechnicianTaskStage stage = switch (r.getStatus()) {
            case DRAFT -> TechnicianTaskStage.PENDING_ACCEPTANCE;
            case INSPECTION_IN_PROGRESS, AI_ANALYZING, NEEDS_REWORK -> TechnicianTaskStage.IN_PROGRESS;
            case PENDING_APPROVAL -> TechnicianTaskStage.PENDING_INSPECTION;
            case APPROVED, REJECTED -> TechnicianTaskStage.COMPLETED;
        };
        return TechnicianWorkforceDtos.KanbanItemDto.builder()
                .sourceType("INSPECTION")
                .sourceId(r.getId())
                .linkedInspectionId(r.getId())
                .code(r.getRequestCode())
                .title(r.getTitle())
                .workTypeLabel(r.getWorkType().name())
                .areaFloorLabel(r.getFloor() != null ? "Tầng " + r.getFloor().getFloorNumber() : r.getLocationDetail())
                .assetLabel(r.getAsset() != null ? r.getAsset().getCode() + " - " + r.getAsset().getName() : null)
                .priority(ComplaintPriority.MEDIUM)
                .dueDate(null)
                .overdue(false)
                .assignedByName(r.getCreatedBy() != null ? r.getCreatedBy().getFullName() : null)
                .primaryTechnicianName(r.getAssignedTechnician().getFullName())
                .participantNames(List.of(r.getAssignedTechnician().getFullName()))
                .stage(stage)
                .rawStatus(r.getStatus().name())
                .updatedAt(r.getUpdatedAt())
                .build();
    }

    private TechnicianTaskStage mapComplaintStage(ComplaintStatus status) {
        return switch (status) {
            case PENDING, CONFIRMED, ASSIGNED -> TechnicianTaskStage.PENDING_ACCEPTANCE;
            case IN_PROGRESS -> TechnicianTaskStage.IN_PROGRESS;
            case WAITING_RESIDENT -> TechnicianTaskStage.PENDING_INSPECTION;
            case RESOLVED, CLOSED, REJECTED -> TechnicianTaskStage.COMPLETED;
        };
    }

    private TechnicianProfile ensureDefaultProfile(User u, int seq) {
        String code = String.format("TECH-%03d", seq);
        while (profileRepository.existsByEmployeeCode(code)) {
            seq++;
            code = String.format("TECH-%03d", seq);
        }
        return profileRepository.save(TechnicianProfile.builder()
                .user(u)
                .employeeCode(code)
                .primarySpecialty(TechnicianSpecialty.GENERAL_MAINTENANCE)
                .skillsCsv("Bảo trì tổng hợp,Kiểm tra an toàn")
                .workStatus(TechnicianWorkStatus.AVAILABLE)
                .shift(TechnicianShift.FULL_DAY)
                .maxConcurrentTasks(5)
                .build());
    }

    private int computeSkillScore(TechnicianWorkforceDtos.TechnicianSummaryDto t, TechnicianSpecialty reqSpec) {
        if (reqSpec == null) return 35;
        if (t.getPrimarySpecialty() == reqSpec) return 40;
        String skillsJoined = String.join(" ", t.getSkills()).toLowerCase(Locale.ROOT);
        boolean hasSkill = switch (reqSpec) {
            case ELECTRICAL -> skillsJoined.contains("điện") || skillsJoined.contains("chiếu sáng");
            case PLUMBING -> skillsJoined.contains("nước") || skillsJoined.contains("bơm");
            case HVAC -> skillsJoined.contains("điều hòa") || skillsJoined.contains("hvac") || skillsJoined.contains("thông gió");
            case EQUIPMENT -> skillsJoined.contains("thang máy") || skillsJoined.contains("thiết bị") || skillsJoined.contains("pccc");
            case GENERAL_MAINTENANCE -> true;
        };
        return hasSkill ? 28 : 10;
    }

    private int computeWorkloadScore(TechnicianWorkforceDtos.TechnicianSummaryDto t, ComplaintPriority priority) {
        int max = Math.max(1, t.getMaxConcurrentTasks());
        double ratio = (double) t.getActiveTaskCount() / max;
        int score = (int) Math.round(Math.max(0.0, 1.0 - ratio) * 25.0);
        if (priority == ComplaintPriority.URGENT && t.getActiveTaskCount() >= max) {
            score = Math.max(0, score - 5);
        }
        return score;
    }

    private int computeAvailabilityScore(TechnicianWorkStatus status) {
        return switch (status) {
            case AVAILABLE -> 20;
            case BUSY -> 10;
            case ON_LEAVE, SUSPENDED -> 0;
        };
    }

    private int computeDeadlineScore(long overdueCount) {
        if (overdueCount == 0) return 15;
        if (overdueCount == 1) return 8;
        return 0;
    }

    private String buildWorkloadWarning(TechnicianProfile profile, long active, long overdue) {
        if (profile.getWorkStatus() == TechnicianWorkStatus.ON_LEAVE) return "Đang nghỉ phép";
        if (profile.getWorkStatus() == TechnicianWorkStatus.SUSPENDED) return "Tạm ngừng nhận việc";
        if (overdue >= 2) return "Nhiều việc quá hạn (" + overdue + ")";
        if (active >= profile.getMaxConcurrentTasks()) return "Quá tải (" + active + "/" + profile.getMaxConcurrentTasks() + " việc)";
        return null;
    }

    private List<String> parseCsv(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private User findTechnicianUserOrThrow(Long id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên kỹ thuật"));
        boolean isTech = u.getUserRoles().stream().anyMatch(ur -> ur.getRole().getCode() == RoleCode.TECHNICIAN);
        if (!isTech) {
            throw new BusinessException("Người dùng " + u.getFullName() + " không thuộc vai trò Kỹ thuật viên");
        }
        return u;
    }

    private boolean isTechnicianOnly() {
        return SecurityUtils.hasRole(RoleCode.TECHNICIAN)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
    }

    private User getCurrentUser() {
        return userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng hiện tại"));
    }

    private String trimOrNull(String val) {
        if (val == null) return null;
        String t = val.trim();
        return t.isEmpty() ? null : t;
    }
}
