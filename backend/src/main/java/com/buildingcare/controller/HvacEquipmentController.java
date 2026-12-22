package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.enums.HvacEquipmentType;
import com.buildingcare.entity.enums.HvacOperatingStatus;
import com.buildingcare.service.hvac.HvacEquipmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/equipment")
@RequiredArgsConstructor
public class HvacEquipmentController {

    private final HvacEquipmentService equipmentService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<PageResponse<HvacDtos.EquipmentResponse>> listEquipment(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) HvacEquipmentType type,
            @RequestParam(required = false) Integer floor,
            @RequestParam(required = false) String zone,
            @RequestParam(required = false) HvacOperatingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "equipmentCode"));
        return ApiResponse.ok(equipmentService.search(keyword, type, floor, zone, status, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HvacDtos.EquipmentDetailResponse> getEquipmentDetail(@PathVariable Long id) {
        return ApiResponse.ok(equipmentService.getDetail(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.EquipmentResponse> createEquipment(@Valid @RequestBody HvacDtos.EquipmentRequest req) {
        return ApiResponse.ok("Thêm thiết bị HVAC thành công", equipmentService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.EquipmentResponse> updateEquipment(
            @PathVariable Long id,
            @Valid @RequestBody HvacDtos.EquipmentRequest req) {
        return ApiResponse.ok("Cập nhật thiết bị HVAC thành công", equipmentService.update(id, req));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HvacDtos.EquipmentResponse> updateEquipmentStatus(
            @PathVariable Long id,
            @Valid @RequestBody HvacDtos.TechnicianStatusUpdateRequest req) {
        return ApiResponse.ok("Cập nhật trạng thái thiết bị thành công",
                equipmentService.updateOperatingStatus(id, req.getOperatingStatus(), req.getNote()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Void> deleteEquipment(@PathVariable Long id) {
        equipmentService.delete(id);
        return ApiResponse.ok("Đã xóa thiết bị HVAC", null);
    }
}
