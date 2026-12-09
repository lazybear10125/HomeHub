package com.buildingcare.service.ai;

import com.buildingcare.dto.ai.AiComplaintDtos;
import com.buildingcare.dto.complaint.ComplaintDtos;
import com.buildingcare.entity.Complaint;
import com.buildingcare.entity.Resident;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.repository.ComplaintRepository;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.BuildingService;
import com.buildingcare.service.ComplaintService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AiComplaintSubmissionService {

    private static final int MAX_ATTACHMENTS = 5;

    private final ComplaintService complaintService;
    private final ComplaintRepository complaintRepository;
    private final BuildingService buildingService;
    private final ConcurrentHashMap<String, Object> submissionLocks = new ConcurrentHashMap<>();

    public ComplaintDtos.ComplaintResponse confirmAndCreate(AiComplaintDtos.ConfirmAiComplaintRequest req) {
        validateAttachments(req.getAttachments());
        Long userId = SecurityUtils.getCurrentUserId();
        String clientRequestId = req.getClientRequestId().trim();
        String lockKey = userId + ":" + clientRequestId;
        Object lock = submissionLocks.computeIfAbsent(lockKey, k -> new Object());

        try {
            synchronized (lock) {
                ComplaintDtos.CreateComplaintRequest createReq = new ComplaintDtos.CreateComplaintRequest();
                createReq.setApartmentId(req.getApartmentId());
                createReq.setCategoryId(req.getCategoryId());
                createReq.setTitle(req.getTitle());
                createReq.setDescription(req.getDescription());
                createReq.setLocationDetail(req.getLocationDetail());
                createReq.setPriority(req.getPriority());
                createReq.setAttachments(req.getAttachments());

                try {
                    return complaintService.createAiAssistedComplaint(
                            createReq,
                            req.getAiSummary(),
                            req.getAiSuggestedPriority(),
                            req.getAiSuggestedCategoryCode(),
                            clientRequestId
                    );
                } catch (DataIntegrityViolationException ex) {
                    Resident resident = buildingService.getResidentByUserIdOrThrow(userId);
                    Optional<Complaint> existing = complaintRepository
                            .findByResidentIdAndClientRequestId(resident.getId(), clientRequestId);
                    if (existing.isPresent()) {
                        return complaintService.getById(existing.get().getId());
                    }
                    throw ex;
                }
            }
        } finally {
            submissionLocks.remove(lockKey, lock);
        }
    }

    private void validateAttachments(List<ComplaintDtos.AttachmentInput> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        if (attachments.size() > MAX_ATTACHMENTS) {
            throw new BusinessException("Chỉ được đính kèm tối đa " + MAX_ATTACHMENTS + " tệp");
        }
        for (ComplaintDtos.AttachmentInput att : attachments) {
            String url = att != null && att.getFileUrl() != null ? att.getFileUrl().trim() : "";
            String lower = url.toLowerCase(Locale.ROOT);
            boolean hasWhitespaceOrControl = url.chars().anyMatch(ch -> Character.isWhitespace(ch) || Character.isISOControl(ch));
            boolean allowed = !url.isBlank()
                    && !hasWhitespaceOrControl
                    && !lower.contains("javascript:")
                    && !lower.contains("data:")
                    && (lower.startsWith("/uploads/")
                            || lower.startsWith("https://")
                            || lower.startsWith("http://"));
            if (!allowed) {
                throw new BusinessException("Đường dẫn tệp đính kèm không hợp lệ");
            }
        }
    }
}
