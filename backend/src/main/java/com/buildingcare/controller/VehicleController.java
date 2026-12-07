package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.enums.VehicleStatus;
import com.buildingcare.entity.enums.VehicleType;
import com.buildingcare.service.VehicleService;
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
@RequestMapping("/api/vehicles")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<PageResponse<BuildingDtos.VehicleResponse>> listVehicles(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) VehicleType vehicleType,
            @RequestParam(required = false) VehicleStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(vehicleService.searchVehicles(keyword, apartmentId, vehicleType, status, pageable));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<List<BuildingDtos.VehicleResponse>> myVehicles() {
        return ApiResponse.ok(vehicleService.getMyVehicles());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<BuildingDtos.VehicleResponse> register(@Valid @RequestBody BuildingDtos.VehicleRequest req) {
        return ApiResponse.ok("Đăng ký phương tiện thành công", vehicleService.registerVehicle(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<BuildingDtos.VehicleResponse> update(@PathVariable Long id,
                                                            @Valid @RequestBody BuildingDtos.VehicleRequest req) {
        return ApiResponse.ok("Cập nhật phương tiện thành công", vehicleService.updateVehicle(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'RESIDENT')")
    public ApiResponse<BuildingDtos.VehicleResponse> deactivate(@PathVariable Long id) {
        return ApiResponse.ok("Đã ngừng đăng ký phương tiện", vehicleService.deactivateVehicle(id));
    }
}
