package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.contract.ContractDtos;
import com.buildingcare.entity.enums.ContractStatus;
import com.buildingcare.entity.enums.ContractType;
import com.buildingcare.service.ContractService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractService contractService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<PageResponse<ContractDtos.ContractResponse>> searchContracts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) ContractType contractType,
            @RequestParam(required = false) ContractStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(contractService.searchContracts(
                keyword, apartmentId, contractType, status, startFrom, startTo, pageable));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<List<ContractDtos.ContractResponse>> myContracts() {
        return ApiResponse.ok(contractService.getMyContracts());
    }

    @GetMapping("/alerts-summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractAlertSummaryDto> alertSummary() {
        return ApiResponse.ok(contractService.getAlertSummary());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<ContractDtos.ContractResponse> getById(@PathVariable Long id) {
        return ApiResponse.ok(contractService.getById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractResponse> create(@Valid @RequestBody ContractDtos.SaveContractRequest req) {
        return ApiResponse.ok("Tạo hợp đồng thành công", contractService.createContract(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractResponse> update(@PathVariable Long id,
                                                             @Valid @RequestBody ContractDtos.SaveContractRequest req) {
        return ApiResponse.ok("Cập nhật hợp đồng thành công", contractService.updateContract(id, req));
    }

    @PostMapping(value = "/{id}/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractResponse> uploadDocument(@PathVariable Long id,
                                                                     @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok("Tải lên tệp hợp đồng thành công", contractService.uploadDocument(id, file));
    }

    @GetMapping("/{id}/document/download")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long id,
                                                     @RequestParam(defaultValue = "false") boolean attachment) {
        ContractService.DocumentDownload dl = contractService.downloadDocument(id);
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            mediaType = MediaType.parseMediaType(dl.contentType());
        } catch (InvalidMediaTypeException ignored) {
        }
        ContentDisposition disposition = (attachment ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(dl.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(dl.resource());
    }

    @PostMapping("/{id}/verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractResponse> verify(@PathVariable Long id,
                                                             @Valid @RequestBody(required = false) ContractDtos.VerifyContractRequest req) {
        return ApiResponse.ok("Xác minh hợp đồng thành công", contractService.verifyContract(id, req));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractResponse> reject(@PathVariable Long id,
                                                             @Valid @RequestBody ContractDtos.ReasonRequest req) {
        return ApiResponse.ok("Đã từ chối hợp đồng", contractService.rejectContract(id, req));
    }

    @PostMapping("/{id}/request-more-info")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractResponse> requestMoreInfo(@PathVariable Long id,
                                                                      @Valid @RequestBody ContractDtos.ReasonRequest req) {
        return ApiResponse.ok("Đã gửi yêu cầu bổ sung hợp đồng", contractService.requestMoreInfo(id, req));
    }

    @PostMapping("/{id}/extend")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractResponse> extend(@PathVariable Long id,
                                                             @Valid @RequestBody ContractDtos.ExtendContractRequest req) {
        return ApiResponse.ok("Gia hạn hợp đồng thành công", contractService.extendContract(id, req));
    }

    @PostMapping("/{id}/terminate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<ContractDtos.ContractResponse> terminate(@PathVariable Long id,
                                                                @Valid @RequestBody ContractDtos.ReasonRequest req) {
        return ApiResponse.ok("Chấm dứt hợp đồng thành công", contractService.terminateContract(id, req));
    }
}
