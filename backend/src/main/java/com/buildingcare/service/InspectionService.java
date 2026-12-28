package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.inspection.InspectionDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ai.InspectionAiService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class InspectionService {

    private static final DateTimeFormatter CODE_YM = DateTimeFormatter.ofPattern("yyyyMM");

    private final InspectionRequestRepository requestRepository;
    private final InspectionChecklistItemRepository checklistRepository;
    private final InspectionAiAnalysisRepository aiAnalysisRepository;
    private final AcceptanceRecordRepository acceptanceRecordRepository;
    private final InspectionHistoryRepository historyRepository;
    private final BuildingAssetRepository assetRepository;
    private final ComplaintRepository complaintRepository;
    private final MaintenanceScheduleRepository scheduleRepository;
    private final FloorRepository floorRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final InspectionAiService inspectionAiService;
    private final PdfDocumentService pdfDocumentService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public PageResponse<InspectionDtos.InspectionResponse> search(
            String keyword,
            InspectionStatus status,
            InspectionWorkType workType,
            Long floorId,
            Long assetId,
            Pageable pageable) {
        Long technicianFilter = isTechnicianOnly() ? SecurityUtils.getCurrentUserId() : null;
        Page<InspectionRequest> page = requestRepository.search(
                keyword, status, workType, floorId, assetId, technicianFilter, pageable);
        return PageResponse.from(page, r -> toResponse(r, false));
    }

    @Transactional(readOnly = true)
    public InspectionDtos.InspectionResponse getDetail(Long id) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceReadAccess(req);
        return toResponse(req, true);
    }

    @Transactional(readOnly = true)
    public InspectionDtos.StatisticsResponse getStatistics() {
        if (isTechnicianOnly()) {
            Long techId = SecurityUtils.getCurrentUserId();
            return InspectionDtos.StatisticsResponse.builder()
                    .totalRequests(requestRepository.countByAssignedTechnicianId(techId))
                    .draftCount(requestRepository.countByAssignedTechnicianIdAndStatus(techId, InspectionStatus.DRAFT))
                    .inProgressCount(requestRepository.countByAssignedTechnicianIdAndStatus(techId, InspectionStatus.INSPECTION_IN_PROGRESS))
                    .pendingApprovalCount(requestRepository.countByAssignedTechnicianIdAndStatus(techId, InspectionStatus.PENDING_APPROVAL))
                    .approvedCount(requestRepository.countByAssignedTechnicianIdAndStatus(techId, InspectionStatus.APPROVED))
                    .rejectedCount(requestRepository.countByAssignedTechnicianIdAndStatus(techId, InspectionStatus.REJECTED))
                    .needsReworkCount(requestRepository.countByAssignedTechnicianIdAndStatus(techId, InspectionStatus.NEEDS_REWORK))
                    .aiAnalyzedCount(0L)
                    .build();
        }
        return InspectionDtos.StatisticsResponse.builder()
                .totalRequests(requestRepository.count())
                .draftCount(requestRepository.countByStatus(InspectionStatus.DRAFT))
                .inProgressCount(requestRepository.countByStatus(InspectionStatus.INSPECTION_IN_PROGRESS))
                .pendingApprovalCount(requestRepository.countByStatus(InspectionStatus.PENDING_APPROVAL))
                .approvedCount(requestRepository.countByStatus(InspectionStatus.APPROVED))
                .rejectedCount(requestRepository.countByStatus(InspectionStatus.REJECTED))
                .needsReworkCount(requestRepository.countByStatus(InspectionStatus.NEEDS_REWORK))
                .aiAnalyzedCount(aiAnalysisRepository.count())
                .build();
    }

    @Transactional
    public InspectionDtos.InspectionResponse create(InspectionDtos.CreateInspectionRequest dto) {
        User actor = getCurrentUser();
        User technician = resolveTechnician(dto, actor);

        InspectionRequest entity = InspectionRequest.builder()
                .requestCode(generateRequestCode())
                .title(dto.getTitle().trim())
                .workType(dto.getWorkType())
                .asset(dto.getAssetId() != null ? assetRepository.findById(dto.getAssetId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị tòa nhà")) : null)
                .complaint(dto.getComplaintId() != null ? complaintRepository.findById(dto.getComplaintId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phản ánh liên kết")) : null)
                .maintenanceSchedule(dto.getMaintenanceScheduleId() != null ? scheduleRepository.findById(dto.getMaintenanceScheduleId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch bảo trì liên kết")) : null)
                .floor(dto.getFloorId() != null ? floorRepository.findById(dto.getFloorId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tầng")) : null)
                .locationDetail(trimOrNull(dto.getLocationDetail()))
                .assignedTechnician(technician)
                .workCompletedAt(dto.getWorkCompletedAt() != null ? dto.getWorkCompletedAt() : LocalDateTime.now())
                .requestedAt(LocalDateTime.now())
                .executionSummary(dto.getExecutionSummary().trim())
                .evidenceImagesJson(toJson(dto.getEvidenceImages()))
                .status(InspectionStatus.DRAFT)
                .reworkRound(1)
                .createdBy(actor)
                .build();

        InspectionRequest saved = requestRepository.save(entity);

        if (dto.isAutoGenerateChecklist()) {
            List<InspectionAiService.GeneratedChecklistItem> items = inspectionAiService.generateChecklistItems(saved);
            saveChecklistItems(saved, items);
            saved.setStatus(InspectionStatus.INSPECTION_IN_PROGRESS);
            saved = requestRepository.save(saved);
        }

        recordHistory(saved, "CREATE_REQUEST", null, saved.getStatus(), actor,
                "Tạo yêu cầu kiểm tra & nghiệm thu: " + saved.getTitle());
        notifyManagers("Yêu cầu nghiệm thu mới: " + saved.getRequestCode(),
                technician.getFullName() + " đã tạo yêu cầu nghiệm thu '" + saved.getTitle() + "'.",
                saved.getId());

        activityLogService.log(actor.getId(), actor.getUsername(), "INSPECTION_CREATE", "INSPECTION",
                saved.getId(), "Tạo yêu cầu nghiệm thu " + saved.getRequestCode());

        return toResponse(saved, true);
    }

    @Transactional
    public InspectionDtos.InspectionResponse update(Long id, InspectionDtos.UpdateInspectionRequest dto) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceTechnicianEditAccess(req);
        if (req.getStatus() == InspectionStatus.APPROVED || req.getStatus() == InspectionStatus.REJECTED) {
            throw new ConflictException("Hồ sơ nghiệm thu đã kết thúc, không thể chỉnh sửa");
        }

        req.setTitle(dto.getTitle().trim());
        req.setWorkType(dto.getWorkType());
        req.setAsset(dto.getAssetId() != null ? assetRepository.findById(dto.getAssetId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị tòa nhà")) : null);
        req.setComplaint(dto.getComplaintId() != null ? complaintRepository.findById(dto.getComplaintId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phản ánh liên kết")) : null);
        req.setMaintenanceSchedule(dto.getMaintenanceScheduleId() != null ? scheduleRepository.findById(dto.getMaintenanceScheduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch bảo trì liên kết")) : null);
        req.setFloor(dto.getFloorId() != null ? floorRepository.findById(dto.getFloorId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tầng")) : null);
        req.setLocationDetail(trimOrNull(dto.getLocationDetail()));
        if (dto.getWorkCompletedAt() != null) {
            req.setWorkCompletedAt(dto.getWorkCompletedAt());
        }
        req.setExecutionSummary(dto.getExecutionSummary().trim());
        if (dto.getEvidenceImages() != null) {
            req.setEvidenceImagesJson(toJson(dto.getEvidenceImages()));
        }

        InspectionRequest saved = requestRepository.save(req);
        recordHistory(saved, "UPDATE_REQUEST", saved.getStatus(), saved.getStatus(), getCurrentUser(),
                "Cập nhật thông tin công việc nghiệm thu");
        return toResponse(saved, true);
    }

    @Transactional
    public List<InspectionDtos.ChecklistItemResponse> generateOrUpdateChecklist(
            Long id,
            InspectionDtos.GenerateChecklistRequest dto) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceTechnicianEditAccess(req);
        if (req.getStatus() == InspectionStatus.APPROVED || req.getStatus() == InspectionStatus.REJECTED) {
            throw new ConflictException("Không thể thay đổi checklist của hồ sơ đã kết thúc");
        }

        if (dto != null && !dto.isReplaceExisting()) {
            List<InspectionChecklistItem> existing = checklistRepository.findByInspectionRequestIdOrderByItemOrderAsc(id);
            if (!existing.isEmpty()) {
                return existing.stream().map(this::toChecklistDto).toList();
            }
        }

        checklistRepository.deleteByInspectionRequestId(id);
        List<InspectionAiService.GeneratedChecklistItem> items;
        if (dto != null && dto.getCustomItems() != null && !dto.getCustomItems().isEmpty()) {
            items = dto.getCustomItems().stream()
                    .map(c -> new InspectionAiService.GeneratedChecklistItem(
                            c.getCriteriaName().trim(),
                            c.getRequirementDescription().trim(),
                            c.isMandatory(),
                            trimOrNull(c.getRemediationSuggestion()),
                            false))
                    .toList();
        } else {
            items = inspectionAiService.generateChecklistItems(req);
        }

        List<InspectionChecklistItem> savedItems = saveChecklistItems(req, items);
        InspectionStatus prev = req.getStatus();
        if (prev == InspectionStatus.DRAFT || prev == InspectionStatus.NEEDS_REWORK) {
            req.setStatus(InspectionStatus.INSPECTION_IN_PROGRESS);
            requestRepository.save(req);
        }
        recordHistory(req, "GENERATE_CHECKLIST", prev, req.getStatus(), getCurrentUser(),
                "Tạo checklist kiểm tra gồm " + savedItems.size() + " tiêu chí");
        return savedItems.stream().map(this::toChecklistDto).toList();
    }

    @Transactional
    public InspectionDtos.InspectionResponse saveChecklistResults(
            Long id,
            InspectionDtos.ChecklistResultUpdateRequest dto) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceTechnicianEditAccess(req);
        if (req.getStatus() == InspectionStatus.APPROVED
                || req.getStatus() == InspectionStatus.REJECTED
                || req.getStatus() == InspectionStatus.PENDING_APPROVAL) {
            throw new ConflictException("Hồ sơ ở trạng thái " + req.getStatus() + " không thể cập nhật kết quả kiểm tra");
        }

        List<InspectionChecklistItem> items = checklistRepository.findByInspectionRequestIdOrderByItemOrderAsc(id);
        Map<Long, InspectionChecklistItem> itemMap = new HashMap<>();
        for (InspectionChecklistItem item : items) {
            itemMap.put(item.getId(), item);
        }

        for (InspectionDtos.ChecklistResultItemInput input : dto.getItems()) {
            InspectionChecklistItem target = itemMap.get(input.getItemId());
            if (target == null) {
                throw new ResourceNotFoundException("Không tìm thấy tiêu chí checklist ID " + input.getItemId());
            }
            target.setResult(input.getResult());
            target.setNote(trimOrNull(input.getNote()));
            target.setEvidenceImageUrl(trimOrNull(input.getEvidenceImageUrl()));
            checklistRepository.save(target);
        }

        InspectionStatus prev = req.getStatus();
        if (prev == InspectionStatus.DRAFT || prev == InspectionStatus.NEEDS_REWORK) {
            req.setStatus(InspectionStatus.INSPECTION_IN_PROGRESS);
            requestRepository.save(req);
        }
        recordHistory(req, "SAVE_CHECKLIST_RESULTS", prev, req.getStatus(), getCurrentUser(),
                "Lưu kết quả kiểm tra checklist (Lần " + req.getReworkRound() + ")");
        return toResponse(req, true);
    }

    @Transactional
    public InspectionDtos.AiAnalysisResponse runAiAnalysis(Long id) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceTechnicianEditAccess(req);
        if (req.getStatus() == InspectionStatus.APPROVED || req.getStatus() == InspectionStatus.REJECTED) {
            throw new ConflictException("Hồ sơ đã hoàn tất, không thể chạy lại phân tích AI");
        }

        List<InspectionChecklistItem> items = checklistRepository.findByInspectionRequestIdOrderByItemOrderAsc(id);
        if (items.isEmpty()) {
            throw new BusinessException("Vui lòng tạo checklist trước khi chạy phân tích AI");
        }

        InspectionStatus prev = req.getStatus();
        req.setStatus(InspectionStatus.AI_ANALYZING);
        requestRepository.save(req);

        InspectionAiService.AiAnalysisBundle bundle = inspectionAiService.analyzeInspection(req, items);
        User actor = getCurrentUser();

        InspectionAiAnalysis savedAnalysis = aiAnalysisRepository.save(InspectionAiAnalysis.builder()
                .inspectionRequest(req)
                .roundNumber(req.getReworkRound())
                .overallAssessment(bundle.overallAssessment())
                .completionPercentage(bundle.completionPercentage())
                .passedItemsJson(toJson(bundle.passedItems()))
                .failedItemsJson(toJson(bundle.failedItems()))
                .missingEvidenceJson(toJson(bundle.missingEvidence()))
                .riskLevel(bundle.riskLevel())
                .issuesJson(toJson(bundle.issues()))
                .recommendationsJson(toJson(bundle.recommendations()))
                .suggestedDecision(bundle.suggestedDecision())
                .summary(bundle.summary())
                .aiGenerated(bundle.aiGenerated())
                .modelName(bundle.modelName())
                .fallbackReason(bundle.fallbackReason())
                .build());

        acceptanceRecordRepository.save(AcceptanceRecord.builder()
                .inspectionRequest(req)
                .recordCode(generateRecordCode(req))
                .roundNumber(req.getReworkRound())
                .title(bundle.recordTitle())
                .content(bundle.recordContent())
                .aiOverallComment(bundle.overallAssessment())
                .aiRecommendations(String.join("\n- ", bundle.recommendations()))
                .aiSuggestedDecision(bundle.suggestedDecision())
                .decision("DRAFT")
                .preparedBy(actor)
                .build());

        req.setStatus(InspectionStatus.INSPECTION_IN_PROGRESS);
        requestRepository.save(req);

        recordHistory(req, "AI_ANALYSIS", prev, InspectionStatus.INSPECTION_IN_PROGRESS, actor,
                "AI hoàn tất phân tích (Rủi ro: " + bundle.riskLevel() + ", Đề xuất: " + bundle.suggestedDecision() + ")");

        notificationService.notifyUser(
                req.getAssignedTechnician(),
                "AI đã hoàn tất phân tích nghiệm thu " + req.getRequestCode(),
                bundle.summary(),
                NotificationType.SYSTEM,
                "INSPECTION",
                req.getId()
        );

        return toAiAnalysisDto(savedAnalysis);
    }

    @Transactional(readOnly = true)
    public List<InspectionDtos.AiAnalysisResponse> getAiAnalyses(Long id) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceReadAccess(req);
        return aiAnalysisRepository.findByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(id)
                .stream()
                .map(this::toAiAnalysisDto)
                .toList();
    }

    @Transactional
    public InspectionDtos.InspectionResponse submitForApproval(Long id) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceTechnicianEditAccess(req);
        if (req.getStatus() == InspectionStatus.APPROVED
                || req.getStatus() == InspectionStatus.REJECTED
                || req.getStatus() == InspectionStatus.PENDING_APPROVAL) {
            throw new ConflictException("Hồ sơ hiện không thể gửi phê duyệt từ trạng thái " + req.getStatus());
        }
        if (req.getStatus() == InspectionStatus.NEEDS_REWORK) {
            throw new BusinessException("Hồ sơ đang yêu cầu khắc phục. Vui lòng cập nhật lại kết quả checklist trước khi gửi nghiệm thu");
        }
        if (req.getReworkRound() > 1) {
            boolean updatedInCurrentRound = historyRepository.findByInspectionRequestIdWithActor(id).stream()
                    .anyMatch(h -> h.getRoundNumber() == req.getReworkRound()
                            && ("SAVE_CHECKLIST_RESULTS".equals(h.getAction())
                            || "GENERATE_CHECKLIST".equals(h.getAction())));
            if (!updatedInCurrentRound) {
                throw new BusinessException("Vui lòng cập nhật kết quả checklist cho vòng kiểm tra lại #"
                        + req.getReworkRound() + " trước khi gửi nghiệm thu");
            }
        }

        List<InspectionChecklistItem> items = checklistRepository.findByInspectionRequestIdOrderByItemOrderAsc(id);
        if (items.isEmpty()) {
            throw new BusinessException("Hồ sơ chưa có checklist kiểm tra");
        }

        boolean hasUnfinishedMandatory = items.stream()
                .anyMatch(i -> i.isMandatory() && i.getResult() == ChecklistItemResult.PENDING);
        if (hasUnfinishedMandatory) {
            throw new BusinessException("Còn tiêu chí bắt buộc chưa có kết quả kiểm tra (PENDING), không thể gửi nghiệm thu");
        }

        // Ensure a draft acceptance record exists even if AI was skipped
        if (acceptanceRecordRepository.findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(id).isEmpty()) {
            InspectionAiService.AiAnalysisBundle fallback = inspectionAiService.analyzeInspection(req, items);
            acceptanceRecordRepository.save(AcceptanceRecord.builder()
                    .inspectionRequest(req)
                    .recordCode(generateRecordCode(req))
                    .roundNumber(req.getReworkRound())
                    .title(fallback.recordTitle())
                    .content(fallback.recordContent())
                    .aiOverallComment(fallback.overallAssessment())
                    .aiRecommendations(String.join("\n- ", fallback.recommendations()))
                    .aiSuggestedDecision(fallback.suggestedDecision())
                    .decision("DRAFT")
                    .preparedBy(getCurrentUser())
                    .build());
        }

        InspectionStatus prev = req.getStatus();
        req.setStatus(InspectionStatus.PENDING_APPROVAL);
        InspectionRequest saved = requestRepository.save(req);

        User actor = getCurrentUser();
        recordHistory(saved, "SUBMIT_FOR_APPROVAL", prev, InspectionStatus.PENDING_APPROVAL, actor,
                "Gửi hồ sơ nghiệm thu lên Manager phê duyệt (Lần " + saved.getReworkRound() + ")");
        notifyManagers("Hồ sơ chờ phê duyệt nghiệm thu: " + saved.getRequestCode(),
                actor.getFullName() + " đã gửi hồ sơ '" + saved.getTitle() + "' chờ phê duyệt.",
                saved.getId());

        return toResponse(saved, true);
    }

    @Transactional
    public InspectionDtos.AcceptanceRecordResponse updateAcceptanceRecord(
            Long id,
            InspectionDtos.UpdateAcceptanceRecordRequest dto) {
        InspectionRequest req = findRequestOrThrow(id);
        AcceptanceRecord record = acceptanceRecordRepository
                .findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(id)
                .orElseThrow(() -> new ResourceNotFoundException("Chưa có dự thảo biên bản nghiệm thu"));
        if ("APPROVED".equals(record.getDecision()) || "REJECTED".equals(record.getDecision())) {
            throw new ConflictException("Biên bản đã được quyết định, không thể chỉnh sửa");
        }
        record.setTitle(dto.getTitle().trim());
        record.setContent(dto.getContent().trim());
        record.setManagerNote(trimOrNull(dto.getManagerNote()));
        AcceptanceRecord saved = acceptanceRecordRepository.save(record);
        recordHistory(req, "EDIT_ACCEPTANCE_RECORD", req.getStatus(), req.getStatus(), getCurrentUser(),
                "Cập nhật nội dung biên bản nghiệm thu " + saved.getRecordCode());
        return toAcceptanceRecordDto(saved);
    }

    @Transactional
    public InspectionDtos.InspectionResponse approve(Long id, InspectionDtos.ManagerDecisionRequest dto) {
        InspectionRequest req = findRequestOrThrow(id);
        if (req.getStatus() != InspectionStatus.PENDING_APPROVAL) {
            throw new ConflictException("Chỉ có thể phê duyệt hồ sơ đang ở trạng thái PENDING_APPROVAL");
        }
        User manager = getCurrentUser();
        req.setStatus(InspectionStatus.APPROVED);
        req.setInspector(manager);
        InspectionRequest saved = requestRepository.save(req);

        acceptanceRecordRepository.findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(id)
                .ifPresent(record -> {
                    record.setDecision("APPROVED");
                    record.setManagerNote(dto != null ? trimOrNull(dto.getNote()) : null);
                    record.setApprovedBy(manager);
                    record.setApprovedAt(LocalDateTime.now());
                    acceptanceRecordRepository.save(record);
                });

        String note = dto != null && dto.getNote() != null && !dto.getNote().isBlank()
                ? dto.getNote().trim()
                : "Đã phê duyệt nghiệm thu đạt yêu cầu";
        recordHistory(saved, "APPROVE", InspectionStatus.PENDING_APPROVAL, InspectionStatus.APPROVED, manager, note);

        notificationService.notifyUser(
                saved.getAssignedTechnician(),
                "Nghiệm thu đã được phê duyệt: " + saved.getRequestCode(),
                manager.getFullName() + " đã phê duyệt nghiệm thu '" + saved.getTitle() + "'.",
                NotificationType.SYSTEM,
                "INSPECTION",
                saved.getId()
        );
        activityLogService.log(manager.getId(), manager.getUsername(), "INSPECTION_APPROVE", "INSPECTION",
                saved.getId(), "Phê duyệt nghiệm thu " + saved.getRequestCode());

        return toResponse(saved, true);
    }

    @Transactional
    public InspectionDtos.InspectionResponse reject(Long id, InspectionDtos.ManagerDecisionRequest dto) {
        InspectionRequest req = findRequestOrThrow(id);
        if (req.getStatus() != InspectionStatus.PENDING_APPROVAL) {
            throw new ConflictException("Chỉ có thể từ chối hồ sơ đang ở trạng thái PENDING_APPROVAL");
        }
        User manager = getCurrentUser();
        req.setStatus(InspectionStatus.REJECTED);
        req.setInspector(manager);
        InspectionRequest saved = requestRepository.save(req);

        acceptanceRecordRepository.findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(id)
                .ifPresent(record -> {
                    record.setDecision("REJECTED");
                    record.setManagerNote(dto != null ? trimOrNull(dto.getNote()) : null);
                    record.setApprovedBy(manager);
                    record.setApprovedAt(LocalDateTime.now());
                    acceptanceRecordRepository.save(record);
                });

        String note = dto != null && dto.getNote() != null && !dto.getNote().isBlank()
                ? dto.getNote().trim()
                : "Từ chối nghiệm thu";
        recordHistory(saved, "REJECT", InspectionStatus.PENDING_APPROVAL, InspectionStatus.REJECTED, manager, note);

        notificationService.notifyUser(
                saved.getAssignedTechnician(),
                "Nghiệm thu bị từ chối: " + saved.getRequestCode(),
                manager.getFullName() + " đã từ chối nghiệm thu '" + saved.getTitle() + "'. Lý do: " + note,
                NotificationType.SYSTEM,
                "INSPECTION",
                saved.getId()
        );
        activityLogService.log(manager.getId(), manager.getUsername(), "INSPECTION_REJECT", "INSPECTION",
                saved.getId(), "Từ chối nghiệm thu " + saved.getRequestCode());

        return toResponse(saved, true);
    }

    @Transactional
    public InspectionDtos.InspectionResponse requestRework(Long id, InspectionDtos.ReworkDecisionRequest dto) {
        InspectionRequest req = findRequestOrThrow(id);
        if (req.getStatus() != InspectionStatus.PENDING_APPROVAL && req.getStatus() != InspectionStatus.INSPECTION_IN_PROGRESS) {
            throw new ConflictException("Không thể yêu cầu khắc phục từ trạng thái " + req.getStatus());
        }
        User manager = getCurrentUser();
        InspectionStatus prev = req.getStatus();
        req.setStatus(InspectionStatus.NEEDS_REWORK);
        req.setInspector(manager);
        req.setReworkReason(dto.getReason().trim());
        req.setReworkRound(req.getReworkRound() + 1);
        InspectionRequest saved = requestRepository.save(req);

        acceptanceRecordRepository.findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(id)
                .ifPresent(record -> {
                    record.setDecision("NEEDS_REWORK");
                    record.setManagerNote(dto.getReason().trim());
                    acceptanceRecordRepository.save(record);
                });

        recordHistory(saved, "REQUEST_REWORK", prev, InspectionStatus.NEEDS_REWORK, manager, dto.getReason().trim());

        notificationService.notifyUser(
                saved.getAssignedTechnician(),
                "Yêu cầu khắc phục & kiểm tra lại: " + saved.getRequestCode(),
                manager.getFullName() + " yêu cầu khắc phục: " + dto.getReason().trim(),
                NotificationType.SYSTEM,
                "INSPECTION",
                saved.getId()
        );
        activityLogService.log(manager.getId(), manager.getUsername(), "INSPECTION_REWORK", "INSPECTION",
                saved.getId(), "Yêu cầu khắc phục " + saved.getRequestCode());

        return toResponse(saved, true);
    }

    @Transactional(readOnly = true)
    public List<InspectionDtos.HistoryResponse> getHistory(Long id) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceReadAccess(req);
        return historyRepository.findByInspectionRequestIdWithActor(id)
                .stream()
                .map(h -> InspectionDtos.HistoryResponse.builder()
                        .id(h.getId())
                        .roundNumber(h.getRoundNumber())
                        .action(h.getAction())
                        .fromStatus(h.getFromStatus())
                        .toStatus(h.getToStatus())
                        .actorName(h.getActor() != null ? h.getActor().getFullName() : null)
                        .note(h.getNote())
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InspectionDtos.AcceptanceRecordResponse> getAcceptanceRecords(Long id) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceReadAccess(req);
        return acceptanceRecordRepository.findByInspectionRequestIdOrderByRoundDesc(id)
                .stream()
                .map(this::toAcceptanceRecordDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] exportAcceptanceRecordPdf(Long id) {
        InspectionRequest req = findRequestOrThrow(id);
        enforceReadAccess(req);
        AcceptanceRecord record = acceptanceRecordRepository
                .findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(id)
                .orElseThrow(() -> new ResourceNotFoundException("Chưa có biên bản nghiệm thu để xuất PDF"));
        return pdfDocumentService.renderTextDocumentPdf(record.getTitle(), record.getRecordCode(), record.getContent());
    }

    private List<InspectionChecklistItem> saveChecklistItems(
            InspectionRequest req,
            List<InspectionAiService.GeneratedChecklistItem> items) {
        List<InspectionChecklistItem> saved = new ArrayList<>();
        int order = 1;
        for (InspectionAiService.GeneratedChecklistItem item : items) {
            saved.add(checklistRepository.save(InspectionChecklistItem.builder()
                    .inspectionRequest(req)
                    .itemOrder(order++)
                    .criteriaName(item.criteriaName())
                    .requirementDescription(item.requirementDescription())
                    .mandatory(item.mandatory())
                    .result(ChecklistItemResult.PENDING)
                    .remediationSuggestion(item.remediationSuggestion())
                    .aiGenerated(item.aiGenerated())
                    .build()));
        }
        return saved;
    }

    private void recordHistory(
            InspectionRequest req,
            String action,
            InspectionStatus fromStatus,
            InspectionStatus toStatus,
            User actor,
            String note) {
        historyRepository.save(InspectionHistory.builder()
                .inspectionRequest(req)
                .roundNumber(req.getReworkRound())
                .action(action)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .actor(actor)
                .note(note != null && note.length() > 1000 ? note.substring(0, 997) + "..." : note)
                .build());
    }

    private void notifyManagers(String title, String content, Long refId) {
        List<User> managers = userRepository.findActiveByRole(RoleCode.MANAGER);
        for (User mgr : managers) {
            notificationService.notifyUser(mgr, title, content, NotificationType.SYSTEM, "INSPECTION", refId);
        }
    }

    private User resolveTechnician(InspectionDtos.CreateInspectionRequest dto, User actor) {
        if (isTechnicianOnly() || dto.getAssignedTechnicianId() == null) {
            return actor;
        }
        return userRepository.findById(dto.getAssignedTechnicianId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kỹ thuật viên được phân công"));
    }

    private void enforceReadAccess(InspectionRequest req) {
        if (isTechnicianOnly() && !req.getAssignedTechnician().getId().equals(SecurityUtils.getCurrentUserId())) {
            throw new ForbiddenException("Bạn không có quyền truy cập hồ sơ nghiệm thu của kỹ thuật viên khác");
        }
    }

    private void enforceTechnicianEditAccess(InspectionRequest req) {
        if (isTechnicianOnly() && !req.getAssignedTechnician().getId().equals(SecurityUtils.getCurrentUserId())) {
            throw new ForbiddenException("Bạn chỉ được thao tác trên yêu cầu nghiệm thu được phân công cho mình");
        }
    }

    private boolean isTechnicianOnly() {
        return SecurityUtils.hasRole(RoleCode.TECHNICIAN)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
    }

    private InspectionRequest findRequestOrThrow(Long id) {
        return requestRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu nghiệm thu"));
    }

    private User getCurrentUser() {
        return userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng hiện tại"));
    }

    private String generateRequestCode() {
        String ym = LocalDateTime.now().format(CODE_YM);
        String candidate;
        do {
            candidate = "INSP-" + ym + "-" + (1000 + new Random().nextInt(9000));
        } while (requestRepository.existsByRequestCode(candidate));
        return candidate;
    }

    private String generateRecordCode(InspectionRequest req) {
        String base = "BB-" + req.getRequestCode() + "-R" + req.getReworkRound();
        if (!acceptanceRecordRepository.existsByRecordCode(base)) {
            return base;
        }
        return base + "-" + (100 + new Random().nextInt(900));
    }

    private InspectionDtos.InspectionResponse toResponse(InspectionRequest r, boolean includeDetails) {
        List<InspectionChecklistItem> items = checklistRepository.findByInspectionRequestIdOrderByItemOrderAsc(r.getId());
        int total = items.size();
        int completed = (int) items.stream().filter(i -> i.getResult() != ChecklistItemResult.PENDING).count();
        int failed = (int) items.stream().filter(i -> i.getResult() == ChecklistItemResult.FAIL).count();

        InspectionDtos.AiAnalysisResponse latestAi = includeDetails
                ? aiAnalysisRepository.findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(r.getId())
                    .map(this::toAiAnalysisDto).orElse(null)
                : null;
        InspectionDtos.AcceptanceRecordResponse latestRecord = includeDetails
                ? acceptanceRecordRepository.findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(r.getId())
                    .map(this::toAcceptanceRecordDto).orElse(null)
                : null;

        return InspectionDtos.InspectionResponse.builder()
                .id(r.getId())
                .requestCode(r.getRequestCode())
                .title(r.getTitle())
                .workType(r.getWorkType())
                .assetId(r.getAsset() != null ? r.getAsset().getId() : null)
                .assetCode(r.getAsset() != null ? r.getAsset().getCode() : null)
                .assetName(r.getAsset() != null ? r.getAsset().getName() : null)
                .complaintId(r.getComplaint() != null ? r.getComplaint().getId() : null)
                .complaintCode(r.getComplaint() != null ? r.getComplaint().getTitle() : null)
                .maintenanceScheduleId(r.getMaintenanceSchedule() != null ? r.getMaintenanceSchedule().getId() : null)
                .maintenanceScheduleTitle(r.getMaintenanceSchedule() != null ? r.getMaintenanceSchedule().getTitle() : null)
                .floorId(r.getFloor() != null ? r.getFloor().getId() : null)
                .floorNumber(r.getFloor() != null ? r.getFloor().getFloorNumber() : null)
                .floorName(r.getFloor() != null ? r.getFloor().getName() : null)
                .locationDetail(r.getLocationDetail())
                .assignedTechnicianId(r.getAssignedTechnician().getId())
                .assignedTechnicianName(r.getAssignedTechnician().getFullName())
                .inspectorId(r.getInspector() != null ? r.getInspector().getId() : null)
                .inspectorName(r.getInspector() != null ? r.getInspector().getFullName() : null)
                .workCompletedAt(r.getWorkCompletedAt())
                .requestedAt(r.getRequestedAt())
                .executionSummary(r.getExecutionSummary())
                .evidenceImages(fromJsonList(r.getEvidenceImagesJson()))
                .status(r.getStatus())
                .reworkRound(r.getReworkRound())
                .reworkReason(r.getReworkReason())
                .createdByName(r.getCreatedBy() != null ? r.getCreatedBy().getFullName() : null)
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .totalChecklistItems(total)
                .completedChecklistItems(completed)
                .failedChecklistItems(failed)
                .checklistItems(includeDetails ? items.stream().map(this::toChecklistDto).toList() : null)
                .latestAiAnalysis(latestAi)
                .latestAcceptanceRecord(latestRecord)
                .build();
    }

    private InspectionDtos.ChecklistItemResponse toChecklistDto(InspectionChecklistItem i) {
        return InspectionDtos.ChecklistItemResponse.builder()
                .id(i.getId())
                .itemOrder(i.getItemOrder())
                .criteriaName(i.getCriteriaName())
                .requirementDescription(i.getRequirementDescription())
                .mandatory(i.isMandatory())
                .result(i.getResult())
                .note(i.getNote())
                .evidenceImageUrl(i.getEvidenceImageUrl())
                .remediationSuggestion(i.getRemediationSuggestion())
                .aiGenerated(i.isAiGenerated())
                .updatedAt(i.getUpdatedAt())
                .build();
    }

    private InspectionDtos.AiAnalysisResponse toAiAnalysisDto(InspectionAiAnalysis a) {
        return InspectionDtos.AiAnalysisResponse.builder()
                .id(a.getId())
                .roundNumber(a.getRoundNumber())
                .overallAssessment(a.getOverallAssessment())
                .completionPercentage(a.getCompletionPercentage())
                .passedItems(fromJsonList(a.getPassedItemsJson()))
                .failedItems(fromJsonList(a.getFailedItemsJson()))
                .missingEvidence(fromJsonList(a.getMissingEvidenceJson()))
                .riskLevel(a.getRiskLevel())
                .issues(fromJsonList(a.getIssuesJson()))
                .recommendations(fromJsonList(a.getRecommendationsJson()))
                .suggestedDecision(a.getSuggestedDecision())
                .summary(a.getSummary())
                .aiGenerated(a.isAiGenerated())
                .modelName(a.getModelName())
                .fallbackReason(a.getFallbackReason())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private InspectionDtos.AcceptanceRecordResponse toAcceptanceRecordDto(AcceptanceRecord ar) {
        return InspectionDtos.AcceptanceRecordResponse.builder()
                .id(ar.getId())
                .recordCode(ar.getRecordCode())
                .roundNumber(ar.getRoundNumber())
                .title(ar.getTitle())
                .content(ar.getContent())
                .aiOverallComment(ar.getAiOverallComment())
                .aiRecommendations(ar.getAiRecommendations())
                .aiSuggestedDecision(ar.getAiSuggestedDecision())
                .decision(ar.getDecision())
                .managerNote(ar.getManagerNote())
                .preparedByName(ar.getPreparedBy() != null ? ar.getPreparedBy().getFullName() : null)
                .approvedByName(ar.getApprovedBy() != null ? ar.getApprovedBy().getFullName() : null)
                .approvedAt(ar.getApprovedAt())
                .createdAt(ar.getCreatedAt())
                .updatedAt(ar.getUpdatedAt())
                .build();
    }

    private String toJson(List<String> list) {
        if (list == null) return "[]";
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private List<String> fromJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String trimOrNull(String val) {
        if (val == null) return null;
        String t = val.trim();
        return t.isEmpty() ? null : t;
    }
}
