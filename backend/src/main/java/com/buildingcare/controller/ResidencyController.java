package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.dto.residency.ResidencyDtos;
import com.buildingcare.entity.enums.DocumentType;
import com.buildingcare.entity.enums.ResidencyRequestStatus;
import com.buildingcare.entity.enums.ResidencyRequestType;
import com.buildingcare.service.ResidencyVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ResidencyController {

    private final ResidencyVerificationService residencyService;

    // --- Apartment Directory for Authenticated Residents ---

    @GetMapping("/apartments/directory")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<List<ResidencyDtos.ApartmentDirectoryItemDto>> getApartmentDirectory() {
        return ApiResponse.ok(residencyService.getApartmentDirectory());
    }

    @GetMapping("/apartments/lookup")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<ResidencyDtos.ApartmentLookupDto> lookupApartmentByCode(
            @RequestParam("code") String code,
            @RequestParam(required = false) Integer floorNumber) {
        return ApiResponse.ok(residencyService.lookupApartmentByCode(code, floorNumber));
    }

    @GetMapping("/apartments/lookup-by-location")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<ResidencyDtos.ApartmentLookupDto> lookupApartmentByLocation(
            @RequestParam("buildingId") Long buildingId,
            @RequestParam("floorNumber") Integer floorNumber,
            @RequestParam("apartmentNumber") String apartmentNumber) {
        return ApiResponse.ok(residencyService.lookupApartmentByLocation(buildingId, floorNumber, apartmentNumber));
    }

    // --- Resident Self-Service Apartments & Invitations ---

    @GetMapping("/residents/me/apartments")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<List<ResidencyDtos.MyApartmentOverviewDto>> getMyApartmentsOverview() {
        return ApiResponse.ok(residencyService.getMyApartmentOverviews());
    }

    @GetMapping("/residents/me/invitations")
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN', 'MANAGER')")
    public ApiResponse<List<ResidencyDtos.InvitationResponse>> getMyInvitations() {
        return ApiResponse.ok(residencyService.getMyInvitations());
    }

    @PostMapping("/residents/me/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.InvitationResponse> createInvitation(
            @Valid @RequestBody ResidencyDtos.CreateInvitationRequest req) {
        return ApiResponse.ok("Đã gửi lời mời thành viên gia đình", residencyService.createInvitation(req));
    }

    @PostMapping("/residents/me/invitations/{id}/accept")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> acceptInvitation(@PathVariable Long id) {
        return ApiResponse.ok("Đã xác nhận lời mời và gửi Ban quản lý phê duyệt",
                residencyService.acceptInvitation(id));
    }

    @PostMapping("/residents/me/invitations/{id}/cancel")
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN', 'MANAGER')")
    public ApiResponse<Void> cancelInvitation(@PathVariable Long id) {
        residencyService.cancelInvitation(id);
        return ApiResponse.ok("Đã hủy lời mời", null);
    }

    // --- Resident Residency Requests ---

    @PostMapping("/residency-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> submitRequest(
            @Valid @RequestBody ResidencyDtos.CreateResidencyRequest req) {
        return ApiResponse.ok("Gửi yêu cầu liên kết căn hộ thành công", residencyService.submitRequest(req));
    }

    @GetMapping("/residency-requests/my")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<List<ResidencyDtos.ResidencyRequestResponse>> getMyRequests() {
        return ApiResponse.ok(residencyService.getMyRequests());
    }

    @GetMapping("/residency-requests/{id}")
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> getRequestDetail(@PathVariable Long id) {
        return ApiResponse.ok(residencyService.getRequestDetail(id));
    }

    @PutMapping("/residency-requests/{id}/resubmit")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> resubmitRequest(
            @PathVariable Long id,
            @Valid @RequestBody ResidencyDtos.ResubmitResidencyRequest req) {
        return ApiResponse.ok("Đã gửi lại hồ sơ chờ xác minh", residencyService.resubmitRequest(id, req));
    }

    @PostMapping("/residency-requests/{id}/cancel")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> cancelRequest(@PathVariable Long id) {
        return ApiResponse.ok("Đã hủy yêu cầu liên kết căn hộ", residencyService.cancelRequest(id));
    }

    @PostMapping(value = "/residency-requests/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.ResidencyDocumentDto> uploadDocument(
            @PathVariable Long id,
            @RequestParam("documentType") DocumentType documentType,
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok("Tải lên tài liệu thành công",
                residencyService.uploadDocument(id, documentType, file));
    }

    @GetMapping("/residency-documents/{docId}/download")
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN', 'MANAGER')")
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long docId) {
        ResidencyVerificationService.DocumentDownload dl = residencyService.downloadDocument(docId);
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (dl.contentType() != null && !dl.contentType().isBlank()) {
            try {
                mediaType = MediaType.parseMediaType(dl.contentType());
            } catch (InvalidMediaTypeException ignored) {
            }
        }
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(dl.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(dl.resource());
    }

    @PostMapping("/residents/{id}/send-activation")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Map<String, Object>> sendResidentActivation(@PathVariable Long id) {
        return ApiResponse.ok("Đã tạo liên kết kích hoạt tài khoản", residencyService.issueResidentActivation(id));
    }

    // --- Manager Verification & Lifecycle Endpoints ---

    @GetMapping("/manager/residency-requests")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<PageResponse<ResidencyDtos.ResidencyRequestResponse>> listForManager(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) ResidencyRequestType requestType,
            @RequestParam(required = false) ResidencyRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "submittedAt"));
        return ApiResponse.ok(residencyService.searchRequestsForManager(keyword, requestType, status, pageable));
    }

    @GetMapping("/manager/residency-requests/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> getDetailForManager(@PathVariable Long id) {
        return ApiResponse.ok(residencyService.getRequestDetail(id));
    }

    @PostMapping("/manager/residency-requests/offline")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> createOfflineRequest(
            @Valid @RequestBody ResidencyDtos.OfflineResidencyRequest req) {
        return ApiResponse.ok("Đã tiếp nhận hồ sơ trực tiếp và đưa vào hàng chờ phê duyệt",
                residencyService.createOfflineRequest(req));
    }

    @PostMapping("/manager/residency-requests/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> approveRequest(@PathVariable Long id) {
        return ApiResponse.ok("Phê duyệt yêu cầu thành công", residencyService.approveRequest(id));
    }

    @PostMapping("/manager/residency-requests/{id}/request-more-info")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> requestMoreInfo(
            @PathVariable Long id,
            @Valid @RequestBody ResidencyDtos.RequestMoreInfoRequest req) {
        return ApiResponse.ok("Đã gửi yêu cầu bổ sung thông tin", residencyService.requestMoreInfo(id, req));
    }

    @PostMapping("/manager/residency-requests/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.ResidencyRequestResponse> rejectRequest(
            @PathVariable Long id,
            @Valid @RequestBody ResidencyDtos.RejectResidencyRequest req) {
        return ApiResponse.ok("Đã từ chối yêu cầu", residencyService.rejectRequest(id, req));
    }

    @PostMapping("/manager/tenancies/expire-overdue")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Map<String, Integer>> expireOverdueTenancies() {
        int count = residencyService.expireOverdueTenancies();
        return ApiResponse.ok("Đã cập nhật hợp đồng thuê hết hạn", Map.of("expiredCount", count));
    }

    @PostMapping("/manager/tenancies/{residencyId}/renew")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.ResidencyItemDto> renewTenancy(
            @PathVariable Long residencyId,
            @Valid @RequestBody ResidencyDtos.RenewTenancyRequest req) {
        return ApiResponse.ok("Gia hạn hợp đồng thuê thành công", residencyService.renewTenancy(residencyId, req));
    }

    @PostMapping("/manager/ownerships/{ownerId}/end")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ResidencyDtos.ApartmentOwnerDto> endOwnership(
            @PathVariable Long ownerId,
            @Valid @RequestBody ResidencyDtos.EndOwnershipRequest req) {
        return ApiResponse.ok("Đã kết thúc quyền sở hữu căn hộ", residencyService.endOwnership(ownerId, req));
    }
}
