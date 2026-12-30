package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.enums.ApartmentStatus;
import com.buildingcare.service.BuildingService;
import com.buildingcare.service.ResidentDeactivationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BuildingController {

    private final BuildingService buildingService;
    private final ResidentDeactivationService residentDeactivationService;

    // --- Buildings ---

    @GetMapping("/buildings")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<BuildingDtos.BuildingResponse>> listBuildings() {
        return ApiResponse.ok(buildingService.getAllBuildings());
    }

    @PostMapping("/buildings")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.BuildingResponse> createBuilding(@Valid @RequestBody BuildingDtos.BuildingRequest req) {
        return ApiResponse.ok("Thêm tòa nhà thành công", buildingService.createBuilding(req));
    }

    @PutMapping("/buildings/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.BuildingResponse> updateBuilding(@PathVariable Long id,
                                                                     @Valid @RequestBody BuildingDtos.BuildingRequest req) {
        return ApiResponse.ok("Cập nhật tòa nhà thành công", buildingService.updateBuilding(id, req));
    }

    @DeleteMapping("/buildings/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Void> deleteBuilding(@PathVariable Long id) {
        buildingService.deleteBuilding(id);
        return ApiResponse.ok("Xóa tòa nhà thành công", null);
    }

    // --- Floors ---

    @GetMapping("/floors")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<List<BuildingDtos.FloorResponse>> listFloors(
            @RequestParam(required = false) Long buildingId) {
        return ApiResponse.ok(buildingId == null
                ? buildingService.getAllFloors()
                : buildingService.getAllFloors(buildingId));
    }

    @PostMapping("/floors")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.FloorResponse> createFloor(@Valid @RequestBody BuildingDtos.FloorRequest req) {
        return ApiResponse.ok("Thêm tầng thành công", buildingService.createFloor(req));
    }

    @PutMapping("/floors/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.FloorResponse> updateFloor(@PathVariable Long id,
                                                               @Valid @RequestBody BuildingDtos.FloorRequest req) {
        return ApiResponse.ok("Cập nhật tầng thành công", buildingService.updateFloor(id, req));
    }

    @DeleteMapping("/floors/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Void> deleteFloor(@PathVariable Long id) {
        buildingService.deleteFloor(id);
        return ApiResponse.ok("Xóa tầng thành công", null);
    }

    @GetMapping("/floors/{id}/apartments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<List<BuildingDtos.ApartmentResponse>> getApartmentsByFloor(@PathVariable Long id) {
        return ApiResponse.ok(buildingService.getApartmentsByFloor(id));
    }

    // --- Apartments ---

    @GetMapping("/apartments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<PageResponse<BuildingDtos.ApartmentResponse>> listApartments(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) Long floorId,
            @RequestParam(required = false) Integer floorNumber,
            @RequestParam(required = false) ApartmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "apartmentCode"));
        return ApiResponse.ok(buildingService.searchApartments(keyword, buildingId, floorId, floorNumber, status, pageable));
    }

    @GetMapping("/apartments/my")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<List<BuildingDtos.ApartmentResponse>> getMyApartments() {
        return ApiResponse.ok(buildingService.getMyApartments());
    }

    @GetMapping("/apartments/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'RESIDENT')")
    public ApiResponse<BuildingDtos.ApartmentResponse> getApartment(@PathVariable Long id) {
        return ApiResponse.ok(buildingService.getApartmentById(id));
    }

    @PostMapping("/apartments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.ApartmentResponse> createApartment(@Valid @RequestBody BuildingDtos.ApartmentRequest req) {
        return ApiResponse.ok("Thêm căn hộ thành công", buildingService.createApartment(req));
    }

    @PutMapping("/apartments/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.ApartmentResponse> updateApartment(@PathVariable Long id,
                                                                       @Valid @RequestBody BuildingDtos.ApartmentRequest req) {
        return ApiResponse.ok("Cập nhật căn hộ thành công", buildingService.updateApartment(id, req));
    }

    @DeleteMapping("/apartments/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Void> deleteApartment(@PathVariable Long id) {
        buildingService.deleteApartment(id);
        return ApiResponse.ok("Xóa căn hộ thành công", null);
    }

    // --- Residents & Residency History ---

    @GetMapping("/residents")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<PageResponse<BuildingDtos.ResidentResponse>> listResidents(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(buildingService.searchResidents(keyword, status, pageable));
    }

    @GetMapping("/residents/me")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<BuildingDtos.ResidentResponse> getMyResidentProfile() {
        return ApiResponse.ok(buildingService.getMyResidentProfile());
    }

    @GetMapping("/residents/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<BuildingDtos.ResidentResponse> getResident(@PathVariable Long id) {
        return ApiResponse.ok(buildingService.getResidentById(id));
    }

    @PostMapping("/residents")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.ResidentResponse> createResident(@Valid @RequestBody BuildingDtos.ResidentRequest req) {
        return ApiResponse.ok("Thêm cư dân thành công", buildingService.createResident(req));
    }

    @PutMapping("/residents/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.ResidentResponse> updateResident(@PathVariable Long id,
                                                                     @Valid @RequestBody BuildingDtos.ResidentRequest req) {
        return ApiResponse.ok("Cập nhật cư dân thành công", buildingService.updateResident(id, req));
    }

    @PostMapping("/residents/assign")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.ResidencyItemDto> assignResident(@Valid @RequestBody BuildingDtos.AssignResidentRequest req) {
        return ApiResponse.ok("Liên kết cư dân với căn hộ thành công", buildingService.assignResidentToApartment(req));
    }

    @PostMapping("/residents/residencies/{residencyId}/end")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.ResidencyItemDto> endResidency(@PathVariable Long residencyId,
                                                                   @Valid @RequestBody BuildingDtos.EndResidencyRequest req) {
        return ApiResponse.ok("Kết thúc cư trú thành công", buildingService.endResidency(residencyId, req));
    }

    @PostMapping("/residents/residencies/{residencyId}/move")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<BuildingDtos.ResidencyItemDto> moveApartment(@PathVariable Long residencyId,
                                                                    @Valid @RequestBody BuildingDtos.MoveApartmentRequest req) {
        return ApiResponse.ok("Chuyển căn hộ thành công", buildingService.moveApartment(residencyId, req));
    }

    @GetMapping("/residents/{id}/deactivation-preview")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<BuildingDtos.ResidentDeactivationPreviewResponse> previewResidentDeactivation(@PathVariable Long id) {
        return ApiResponse.ok(residentDeactivationService.previewDeactivation(id));
    }

    @PostMapping("/residents/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<BuildingDtos.ResidentDeactivateResponse> deactivateResident(@PathVariable Long id) {
        BuildingDtos.ResidentDeactivateResponse res = residentDeactivationService.deactivateResident(id);
        return ApiResponse.ok(res.getMessage(), res);
    }
}
